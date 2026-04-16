import io
import os
import sys

from app import app
from db import db
from models import AnalysisResult, ResumeFile, User


def run_smoke_test():
    project_root = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
    sample_resume = os.path.join(project_root, 'sample-resume.pdf')

    if not os.path.exists(sample_resume):
        raise FileNotFoundError(f"Missing sample file: {sample_resume}")

    with open(sample_resume, 'rb') as f:
        pdf_bytes = f.read()

    with app.test_client() as client:
        data = {
            'full_name': 'Smoke Test User',
            'email': 'smoke.test@example.com',
            'phone': '9999999999',
            'college': 'Demo College',
            'graduation_year': '2026',
            'resume': (io.BytesIO(pdf_bytes), 'sample-resume.pdf'),
        }
        response = client.post('/analyze', data=data, content_type='multipart/form-data')

    print('Status:', response.status_code)
    payload = response.get_json(silent=True) or {}
    db_payload = payload.get('database', {})
    print('DB saved:', db_payload.get('saved'))
    print('User ID:', db_payload.get('user_id'))

    if response.status_code != 200:
        print('Smoke test failed: /analyze did not return HTTP 200')
        return False

    if not db_payload.get('saved'):
        print(f"Smoke test failed: persistence flag is false. Reason: {db_payload.get('reason')}")
        return False

    user_id = db_payload.get('user_id')
    resume_file_id = db_payload.get('resume_file_id')
    analysis_result_id = db_payload.get('analysis_result_id')

    if not all([user_id, resume_file_id, analysis_result_id]):
        print('Smoke test failed: one or more database IDs are missing in response payload')
        return False

    with app.app_context():
        user_row = db.session.get(User, user_id)
        resume_row = db.session.get(ResumeFile, resume_file_id)
        analysis_row = db.session.get(AnalysisResult, analysis_result_id)

        if user_row is None or resume_row is None or analysis_row is None:
            print('Smoke test failed: persisted rows could not be found in database')
            return False

        if analysis_row.user_id != user_row.id or analysis_row.resume_file_id != resume_row.id:
            print('Smoke test failed: analysis row foreign keys do not match related records')
            return False

    print('Smoke test passed: persistence verified end to end.')
    return True


if __name__ == '__main__':
    success = run_smoke_test()
    sys.exit(0 if success else 1)

