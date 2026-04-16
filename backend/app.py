import os
import nltk
import re
import hashlib
import secrets
from datetime import datetime, timedelta
from uuid import uuid4

nltk.download('stopwords', quiet=True)

from dotenv import load_dotenv
from flask import Flask, request, jsonify
from flask_cors import CORS
from sqlalchemy.exc import SQLAlchemyError
from werkzeug.security import generate_password_hash, check_password_hash
from werkzeug.utils import secure_filename

from db import db, migrate
from models import (
    AnalysisResult,
    Recruiter,
    RecruiterAnalysis,
    RecruiterSession,
    ResumeFile,
    User,
)
from resume_parser import extract_resume_text
from skills_extractor import load_skills_database, extract_skills, find_missing_skills
from scoring import calculate_resume_score

load_dotenv()

app = Flask(__name__)
app.config['SQLALCHEMY_DATABASE_URI'] = os.getenv('DATABASE_URL', 'sqlite:///resume_analyzer.db')
app.config['SQLALCHEMY_TRACK_MODIFICATIONS'] = False

CORS(app)
db.init_app(app)
migrate.init_app(app, db)

UPLOAD_FOLDER = os.path.join(os.path.dirname(__file__), 'uploads')
PROFILE_UPLOAD_FOLDER = os.path.join(UPLOAD_FOLDER, 'recruiters')
DATASET_FOLDER = os.path.join(os.path.dirname(__file__), '..', 'dataset')
ALLOWED_EXTENSIONS = {'pdf'}
ALLOWED_IMAGE_EXTENSIONS = {'png', 'jpg', 'jpeg', 'webp'}
EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")

os.makedirs(UPLOAD_FOLDER, exist_ok=True)
os.makedirs(PROFILE_UPLOAD_FOLDER, exist_ok=True)


# Create tables automatically for local/demo mode; migrations remain preferred.
with app.app_context():
    db.create_all()


def allowed_file(filename):
    """Check if the uploaded file has a .pdf extension."""
    return '.' in filename and filename.rsplit('.', 1)[1].lower() in ALLOWED_EXTENSIONS


def allowed_image_file(filename):
    """Check if profile photo has a supported image extension."""
    return '.' in filename and filename.rsplit('.', 1)[1].lower() in ALLOWED_IMAGE_EXTENSIONS


def generate_suggestions(detected_skills, missing_skills, resume_score):
    """
    Generate improvement suggestions based on the analysis results.
    Combines dynamic suggestions (based on missing skills) with
    static best-practice tips.

    Parameters:
        detected_skills (list): Skills found in the resume
        missing_skills (list): Important skills not found in the resume
        resume_score (int): The resume-job match score

    Returns:
        list: A list of suggestion strings
    """
    suggestions = []

    if resume_score < 50:
        suggestions.append(
            "Your resume score is low. Tailor your resume to match the job description more closely."
        )

    if len(missing_skills) > 10:
        suggestions.append(
            "You are missing many commonly required skills. "
            "Consider learning: " + ", ".join(missing_skills[:5]) + "."
        )
    elif len(missing_skills) > 5:
        suggestions.append(
            "Consider adding these skills to your resume: " + ", ".join(missing_skills[:5]) + "."
        )

    if len(detected_skills) < 5:
        suggestions.append(
            "Your resume has very few detectable skills. "
            "Add more technical skills and keywords."
        )

    static_tips = [
        "Add a link to your GitHub profile to showcase your projects.",
        "Include brief descriptions of your projects with technologies used.",
        "Add any relevant certifications (e.g., AWS, Google, Coursera).",
        "Mention measurable achievements (e.g., 'Improved load time by 30%').",
        "Keep your resume to 1-2 pages for better readability.",
        "Use action verbs like 'Developed', 'Implemented', 'Designed' to describe your work.",
    ]

    for tip in static_tips:
        if len(suggestions) < 8:
            suggestions.append(tip)

    return suggestions


def build_unique_filename(filename):
    """Create a collision-safe filename so uploads do not overwrite each other."""
    safe_name = secure_filename(filename)
    if not safe_name:
        safe_name = 'upload'
    name, ext = os.path.splitext(safe_name)
    return f"{name}_{uuid4().hex[:8]}{ext}"


def parse_optional_int(value):
    """Parse optional integer form fields and return None for invalid input."""
    if value is None or str(value).strip() == '':
        return None
    try:
        return int(value)
    except ValueError:
        return None


def normalize_email(value):
    """Normalize e-mail values for reliable lookups and uniqueness checks."""
    return (value or '').strip().lower()


def validate_email(value):
    """Return True when an e-mail has a basic valid format."""
    return bool(EMAIL_PATTERN.match(value or ''))


def to_iso(value):
    """Convert datetime objects to ISO-8601 strings."""
    if value is None:
        return None
    return value.isoformat()


def hash_session_token(token):
    """Hash raw session token before storing in DB."""
    return hashlib.sha256(token.encode('utf-8')).hexdigest()


def create_recruiter_session(recruiter_id):
    """Create and persist a new recruiter session token."""
    raw_token = secrets.token_urlsafe(32)
    token_hash = hash_session_token(raw_token)
    session_row = RecruiterSession(
        recruiter_id=recruiter_id,
        token_hash=token_hash,
        created_at=datetime.utcnow(),
        last_seen_at=datetime.utcnow(),
    )
    db.session.add(session_row)
    db.session.flush()
    return raw_token, session_row


def parse_bearer_token():
    """Extract bearer token from Authorization header."""
    auth_header = (request.headers.get('Authorization') or '').strip()
    if not auth_header.lower().startswith('bearer '):
        return None
    token = auth_header[7:].strip()
    return token or None


def get_recruiter_from_request(require_auth=False):
    """
    Resolve recruiter and session from Authorization header.

    Returns:
        tuple: (recruiter, session_row, error_response_or_none)
    """
    token = parse_bearer_token()
    if not token:
        if require_auth:
            return None, None, (jsonify({"error": "Missing Authorization bearer token."}), 401)
        return None, None, None

    session_row = RecruiterSession.query.filter_by(
        token_hash=hash_session_token(token),
        revoked_at=None,
    ).first()
    if session_row is None:
        if require_auth:
            return None, None, (jsonify({"error": "Invalid or expired session token."}), 401)
        return None, None, None

    recruiter = db.session.get(Recruiter, session_row.recruiter_id)
    if recruiter is None or not recruiter.is_active:
        if require_auth:
            return None, None, (jsonify({"error": "Recruiter account is inactive."}), 403)
        return None, None, None

    return recruiter, session_row, None


def recruiter_to_payload(recruiter):
    """Serialize recruiter data for API responses."""
    return {
        "id": recruiter.id,
        "full_name": recruiter.full_name,
        "email": recruiter.email,
        "phone": recruiter.phone,
        "company": recruiter.company,
        "designation": recruiter.designation,
        "profile_photo_path": recruiter.profile_photo_path,
        "created_at": to_iso(recruiter.created_at),
        "last_login_at": to_iso(recruiter.last_login_at),
    }


def ranking_row_to_payload(row):
    """Serialize candidate ranking row for dashboard response."""
    average_score = float(row.average_score) if row.average_score is not None else 0.0
    return {
        "candidate_id": row.candidate_id,
        "candidate_name": row.candidate_name,
        "candidate_email": row.candidate_email,
        "best_score": int(row.best_score or 0),
        "average_score": round(average_score, 2),
        "total_screenings": int(row.total_screenings or 0),
        "last_analyzed_at": to_iso(row.last_analyzed_at),
    }


def fetch_candidate_rankings(recruiter_id):
    """Fetch recruiter-scoped candidate ranking rows."""
    rows = db.session.query(
        User.id.label('candidate_id'),
        User.full_name.label('candidate_name'),
        User.email.label('candidate_email'),
        AnalysisResult.resume_score.label('resume_score'),
        AnalysisResult.analyzed_at.label('analyzed_at'),
    ).join(
        RecruiterAnalysis,
        RecruiterAnalysis.candidate_user_id == User.id,
    ).join(
        AnalysisResult,
        AnalysisResult.id == RecruiterAnalysis.analysis_result_id,
    ).filter(
        RecruiterAnalysis.recruiter_id == recruiter_id,
    ).all()

    aggregated = {}
    for row in rows:
        candidate_id = row.candidate_id
        if candidate_id not in aggregated:
            aggregated[candidate_id] = {
                "candidate_id": candidate_id,
                "candidate_name": row.candidate_name,
                "candidate_email": row.candidate_email,
                "best_score": 0,
                "score_total": 0,
                "total_screenings": 0,
                "last_analyzed_at": None,
            }

        item = aggregated[candidate_id]
        score = int(row.resume_score or 0)
        item['best_score'] = max(item['best_score'], score)
        item['score_total'] += score
        item['total_screenings'] += 1

        if row.analyzed_at and (
            item['last_analyzed_at'] is None or row.analyzed_at > item['last_analyzed_at']
        ):
            item['last_analyzed_at'] = row.analyzed_at

    payload = []
    for item in aggregated.values():
        total_screenings = item['total_screenings']
        average_score = (item['score_total'] / total_screenings) if total_screenings else 0.0
        payload.append({
            "candidate_id": item['candidate_id'],
            "candidate_name": item['candidate_name'],
            "candidate_email": item['candidate_email'],
            "best_score": item['best_score'],
            "average_score": round(average_score, 2),
            "total_screenings": total_screenings,
            "last_analyzed_at": to_iso(item['last_analyzed_at']),
        })

    return payload


@app.route('/auth/signup', methods=['POST'])
def signup_recruiter():
    """Create a recruiter account and return an authenticated session token."""
    full_name = (request.form.get('full_name') or '').strip()
    email = normalize_email(request.form.get('email'))
    password = (request.form.get('password') or '').strip()
    phone = (request.form.get('phone') or '').strip() or None
    company = (request.form.get('company') or '').strip() or None
    designation = (request.form.get('designation') or '').strip() or None

    if not full_name or not email or not password:
        return jsonify({"error": "full_name, email and password are required."}), 400

    if not validate_email(email):
        return jsonify({"error": "Invalid email format."}), 400

    if len(password) < 6:
        return jsonify({"error": "Password must be at least 6 characters long."}), 400

    existing = Recruiter.query.filter_by(email=email).first()
    if existing is not None:
        return jsonify({"error": "Recruiter already exists for this email."}), 409

    profile_photo_path = None
    profile_photo = request.files.get('profile_photo')
    if profile_photo and profile_photo.filename:
        if not allowed_image_file(profile_photo.filename):
            return jsonify({"error": "Profile photo must be PNG, JPG, JPEG, or WEBP."}), 400
        photo_filename = build_unique_filename(profile_photo.filename)
        profile_photo_path = os.path.join('uploads', 'recruiters', photo_filename).replace('\\', '/')
        profile_photo_abs_path = os.path.join(PROFILE_UPLOAD_FOLDER, photo_filename)
        profile_photo.save(profile_photo_abs_path)

    try:
        recruiter = Recruiter(
            full_name=full_name,
            email=email,
            password_hash=generate_password_hash(password),
            phone=phone,
            company=company,
            designation=designation,
            profile_photo_path=profile_photo_path,
            is_active=True,
        )
        db.session.add(recruiter)
        db.session.flush()

        session_token, _ = create_recruiter_session(recruiter.id)
        recruiter.last_login_at = datetime.utcnow()
        db.session.commit()

        return jsonify({
            "message": "Recruiter signup successful.",
            "session_token": session_token,
            "recruiter": recruiter_to_payload(recruiter),
        }), 201
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[ERROR] Recruiter signup failed: {e}")
        return jsonify({"error": "Could not create recruiter account."}), 500


@app.route('/auth/login', methods=['POST'])
def login_recruiter():
    """Authenticate recruiter and return persistent session token."""
    data = request.get_json(silent=True) or request.form
    email = normalize_email(data.get('email'))
    password = (data.get('password') or '').strip()

    if not email or not password:
        return jsonify({"error": "email and password are required."}), 400

    recruiter = Recruiter.query.filter_by(email=email).first()
    if recruiter is None or not check_password_hash(recruiter.password_hash, password):
        return jsonify({"error": "Invalid email or password."}), 401

    if not recruiter.is_active:
        return jsonify({"error": "Recruiter account is inactive."}), 403

    try:
        session_token, _ = create_recruiter_session(recruiter.id)
        recruiter.last_login_at = datetime.utcnow()
        db.session.commit()
        return jsonify({
            "message": "Recruiter login successful.",
            "session_token": session_token,
            "recruiter": recruiter_to_payload(recruiter),
        }), 200
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[ERROR] Recruiter login failed: {e}")
        return jsonify({"error": "Could not complete login."}), 500


@app.route('/auth/session', methods=['GET'])
def verify_recruiter_session():
    """Verify an existing recruiter session token."""
    recruiter, session_row, auth_error = get_recruiter_from_request(require_auth=True)
    if auth_error:
        return auth_error

    try:
        session_row.last_seen_at = datetime.utcnow()
        db.session.commit()
        return jsonify({
            "authenticated": True,
            "recruiter": recruiter_to_payload(recruiter),
        }), 200
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[ERROR] Session verification failed: {e}")
        return jsonify({"error": "Could not verify session."}), 500


@app.route('/auth/logout', methods=['POST'])
def logout_recruiter():
    """Revoke recruiter session token."""
    recruiter, session_row, auth_error = get_recruiter_from_request(require_auth=True)
    if auth_error:
        return auth_error

    try:
        session_row.revoked_at = datetime.utcnow()
        session_row.last_seen_at = datetime.utcnow()
        db.session.commit()
        return jsonify({
            "message": "Recruiter logged out successfully.",
            "recruiter_id": recruiter.id,
        }), 200
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[ERROR] Logout failed: {e}")
        return jsonify({"error": "Could not logout recruiter."}), 500


@app.route('/dashboard/rankings', methods=['GET'])
def recruiter_rankings():
    """Return candidate rankings for the authenticated recruiter."""
    recruiter, session_row, auth_error = get_recruiter_from_request(require_auth=True)
    if auth_error:
        return auth_error

    sort_by = (request.args.get('sort_by') or 'score').strip().lower()
    order = (request.args.get('order') or 'desc').strip().lower()

    try:
        limit = int(request.args.get('limit', 50))
    except ValueError:
        limit = 50
    limit = max(1, min(limit, 200))

    ranking_rows = fetch_candidate_rankings(recruiter.id)
    reverse = order != 'asc'

    if sort_by == 'name':
        ranking_rows.sort(key=lambda row: (row.get('candidate_name') or '').lower(), reverse=reverse)
    elif sort_by == 'average_score':
        ranking_rows.sort(key=lambda row: row.get('average_score') or 0, reverse=reverse)
    elif sort_by == 'screenings':
        ranking_rows.sort(key=lambda row: row.get('total_screenings') or 0, reverse=reverse)
    else:
        sort_by = 'score'
        ranking_rows.sort(key=lambda row: row.get('best_score') or 0, reverse=reverse)

    try:
        session_row.last_seen_at = datetime.utcnow()
        db.session.commit()
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[WARN] Could not update recruiter session heartbeat: {e}")

    return jsonify({
        "recruiter": recruiter_to_payload(recruiter),
        "sort_by": sort_by,
        "order": 'desc' if reverse else 'asc',
        "total_candidates": len(ranking_rows),
        "rankings": ranking_rows[:limit],
    }), 200


@app.route('/dashboard/analytics', methods=['GET'])
def recruiter_analytics():
    """Return recruiter dashboard analytics and trend data."""
    recruiter, session_row, auth_error = get_recruiter_from_request(require_auth=True)
    if auth_error:
        return auth_error

    ranking_rows = fetch_candidate_rankings(recruiter.id)

    analysis_rows = db.session.query(
        AnalysisResult.resume_score,
        AnalysisResult.analyzed_at,
    ).join(
        RecruiterAnalysis,
        RecruiterAnalysis.analysis_result_id == AnalysisResult.id,
    ).filter(
        RecruiterAnalysis.recruiter_id == recruiter.id,
    ).all()

    total_screenings = len(analysis_rows)
    score_values = [int(row.resume_score or 0) for row in analysis_rows]
    unique_candidates = len({row.get('candidate_id') for row in ranking_rows})

    score_distribution = {
        "excellent": 0,
        "good": 0,
        "fair": 0,
        "needs_improvement": 0,
    }
    for score in score_values:
        if score >= 80:
            score_distribution['excellent'] += 1
        elif score >= 60:
            score_distribution['good'] += 1
        elif score >= 40:
            score_distribution['fair'] += 1
        else:
            score_distribution['needs_improvement'] += 1

    today = datetime.utcnow().date()
    trend_days = [today - timedelta(days=offset) for offset in range(13, -1, -1)]
    trend_map = {
        day.isoformat(): {
            "screenings": 0,
            "score_total": 0,
        }
        for day in trend_days
    }

    for row in analysis_rows:
        if row.analyzed_at is None:
            continue
        key = row.analyzed_at.date().isoformat()
        if key in trend_map:
            trend_map[key]['screenings'] += 1
            trend_map[key]['score_total'] += int(row.resume_score or 0)

    daily_trends = []
    for key in sorted(trend_map.keys()):
        screenings = trend_map[key]['screenings']
        score_total = trend_map[key]['score_total']
        avg_score = (score_total / screenings) if screenings > 0 else 0
        daily_trends.append({
            "date": key,
            "screenings": screenings,
            "average_score": round(avg_score, 2),
        })

    try:
        session_row.last_seen_at = datetime.utcnow()
        db.session.commit()
    except SQLAlchemyError as e:
        db.session.rollback()
        print(f"[WARN] Could not update recruiter session heartbeat: {e}")

    return jsonify({
        "recruiter": recruiter_to_payload(recruiter),
        "summary": {
            "total_screenings": total_screenings,
            "unique_candidates": unique_candidates,
            "average_score": round(sum(score_values) / total_screenings, 2) if total_screenings else 0,
            "highest_score": max(score_values) if score_values else 0,
            "lowest_score": min(score_values) if score_values else 0,
        },
        "score_distribution": score_distribution,
        "top_candidates": sorted(
            ranking_rows,
            key=lambda row: row.get('best_score') or 0,
            reverse=True,
        )[:5],
        "daily_trends": daily_trends,
    }), 200


@app.route('/analyze', methods=['POST'])
def analyze_resume():
    """
    POST /analyze
    Accepts a PDF resume file via multipart form upload.
    Optionally accepts user metadata fields for DB persistence.
    Returns JSON with resume score, detected skills, missing skills,
    and improvement suggestions.
    """
    if 'resume' not in request.files:
        return jsonify({"error": "No file uploaded. Please send a 'resume' file."}), 400

    file = request.files['resume']

    if file.filename == '':
        return jsonify({"error": "No file selected."}), 400

    if not allowed_file(file.filename):
        return jsonify({"error": "Only PDF files are allowed."}), 400

    recruiter, recruiter_session, _ = get_recruiter_from_request(require_auth=False)

    full_name = (request.form.get('full_name') or '').strip()
    email = (request.form.get('email') or '').strip().lower()
    phone = (request.form.get('phone') or '').strip() or None
    college = (request.form.get('college') or '').strip() or None
    graduation_year = parse_optional_int(request.form.get('graduation_year'))

    filename = build_unique_filename(file.filename)
    file_path = os.path.join(UPLOAD_FOLDER, filename)
    file.save(file_path)
    print(f"[INFO] File saved to: {file_path}")

    resume_text = extract_resume_text(file_path)

    if not resume_text:
        return jsonify({"error": "Could not extract text from the PDF. The file may be empty or corrupted."}), 400

    print(f"[INFO] Extracted {len(resume_text)} characters from resume.")

    skills_db_path = os.path.join(DATASET_FOLDER, 'skills_db.txt')
    skills_database = load_skills_database(skills_db_path)
    print(f"[INFO] Loaded {len(skills_database)} skills from database.")

    detected_skills = extract_skills(resume_text, skills_database)
    print(f"[INFO] Detected {len(detected_skills)} skills in the resume.")

    job_desc_path = os.path.join(DATASET_FOLDER, 'job_description.txt')
    try:
        with open(job_desc_path, 'r', encoding='utf-8') as f:
            job_description = f.read()
    except OSError as e:
        print(f"[ERROR] Could not load job description: {e}")
        job_description = ""

    resume_score = calculate_resume_score(resume_text, job_description)
    print(f"[INFO] Resume score: {resume_score}/100")

    missing_skills = find_missing_skills(detected_skills, skills_database)
    print(f"[INFO] Missing skills: {len(missing_skills)}")

    suggestions = generate_suggestions(detected_skills, missing_skills, resume_score)

    db_result = {
        "saved": False,
        "reason": "Send 'full_name' and 'email' form fields to persist records.",
        "user_id": None,
        "resume_file_id": None,
        "analysis_result_id": None,
        "recruiter_id": recruiter.id if recruiter else None,
    }

    if full_name and email:
        try:
            user = User.query.filter_by(email=email).first()
            if user is None:
                user = User(
                    full_name=full_name,
                    email=email,
                    phone=phone,
                    college=college,
                    graduation_year=graduation_year,
                )
                db.session.add(user)
                db.session.flush()
            else:
                user.full_name = full_name
                user.phone = phone
                user.college = college
                user.graduation_year = graduation_year

            resume_file = ResumeFile(
                user_id=user.id,
                original_filename=secure_filename(file.filename),
                stored_path=file_path,
            )
            db.session.add(resume_file)
            db.session.flush()

            analysis_row = AnalysisResult(
                user_id=user.id,
                resume_file_id=resume_file.id,
                resume_score=resume_score,
                detected_skills=detected_skills,
                missing_skills=missing_skills,
                suggestions=suggestions,
            )
            db.session.add(analysis_row)
            db.session.flush()

            if recruiter is not None:
                recruiter_link = RecruiterAnalysis(
                    recruiter_id=recruiter.id,
                    analysis_result_id=analysis_row.id,
                    candidate_user_id=user.id,
                )
                db.session.add(recruiter_link)

            if recruiter_session is not None:
                recruiter_session.last_seen_at = datetime.utcnow()

            db.session.commit()

            db_result = {
                "saved": True,
                "reason": None,
                "user_id": user.id,
                "resume_file_id": resume_file.id,
                "analysis_result_id": analysis_row.id,
                "recruiter_id": recruiter.id if recruiter else None,
            }
        except SQLAlchemyError as e:
            db.session.rollback()
            print(f"[ERROR] Database persistence failed: {e}")
            db_result = {
                "saved": False,
                "reason": "Database persistence failed; analysis result still returned.",
                "user_id": None,
                "resume_file_id": None,
                "analysis_result_id": None,
            }

    result = {
        "resume_score": resume_score,
        "detected_skills": detected_skills,
        "missing_skills": missing_skills,
        "suggestions": suggestions,
        "database": db_result,
    }

    print("[INFO] Analysis complete. Returning results.")
    return jsonify(result), 200


if __name__ == '__main__':
    print("=" * 50)
    print("  AI Resume Analyzer - Backend Server")
    print("  Running on http://0.0.0.0:5000")
    print("=" * 50)


    app.run(host='0.0.0.0', port=5000, debug=True)
