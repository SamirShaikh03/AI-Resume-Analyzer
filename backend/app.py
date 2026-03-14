import os
import nltk

nltk.download('stopwords', quiet=True)

from flask import Flask, request, jsonify
from flask_cors import CORS
from werkzeug.utils import secure_filename

from parser import extract_resume_text
from skills_extractor import load_skills_database, extract_skills, find_missing_skills
from scoring import calculate_resume_score

app = Flask(__name__)

CORS(app)

UPLOAD_FOLDER = os.path.join(os.path.dirname(__file__), 'uploads')
DATASET_FOLDER = os.path.join(os.path.dirname(__file__), '..', 'dataset')
ALLOWED_EXTENSIONS = {'pdf'}

os.makedirs(UPLOAD_FOLDER, exist_ok=True)


def allowed_file(filename):
    """Check if the uploaded file has a .pdf extension."""
    return '.' in filename and filename.rsplit('.', 1)[1].lower() in ALLOWED_EXTENSIONS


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


@app.route('/analyze', methods=['POST'])
def analyze_resume():
    """
    POST /analyze
    Accepts a PDF resume file via multipart form upload.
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

    filename = secure_filename(file.filename)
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
    except Exception as e:
        print(f"[ERROR] Could not load job description: {e}")
        job_description = ""

    resume_score = calculate_resume_score(resume_text, job_description)
    print(f"[INFO] Resume score: {resume_score}/100")

    missing_skills = find_missing_skills(detected_skills, skills_database)
    print(f"[INFO] Missing skills: {len(missing_skills)}")

    suggestions = generate_suggestions(detected_skills, missing_skills, resume_score)

    result = {
        "resume_score": resume_score,
        "detected_skills": detected_skills,
        "missing_skills": missing_skills,
        "suggestions": suggestions
    }

    print(f"[INFO] Analysis complete. Returning results.")
    return jsonify(result), 200


if __name__ == '__main__':
    print("=" * 50)
    print("  AI Resume Analyzer - Backend Server")
    print("  Running on http://0.0.0.0:5000")
    print("=" * 50)


    app.run(host='0.0.0.0', port=5000, debug=True)
