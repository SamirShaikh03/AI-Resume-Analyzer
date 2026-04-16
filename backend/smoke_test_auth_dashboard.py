import io
import os
import sys

from app import app


def run_auth_dashboard_smoke_test():
    project_root = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
    sample_resume = os.path.join(project_root, 'sample-resume.pdf')

    if not os.path.exists(sample_resume):
        raise FileNotFoundError(f"Missing sample file: {sample_resume}")

    with open(sample_resume, 'rb') as f:
        pdf_bytes = f.read()

    with app.test_client() as client:
        # 1) Signup recruiter
        signup_payload = {
            'full_name': 'Recruiter Smoke',
            'email': 'recruiter.smoke@example.com',
            'password': 'Test@12345',
            'phone': '9876543210',
            'company': 'Demo Hiring Inc',
            'designation': 'Technical Recruiter',
            'profile_photo': (io.BytesIO(b'not_a_real_image_but_ok_for_smoke'), 'profile.jpg'),
        }
        signup_response = client.post('/auth/signup', data=signup_payload, content_type='multipart/form-data')
        if signup_response.status_code not in (201, 409):
            print('Signup status:', signup_response.status_code)
            print('Signup body:', signup_response.get_json(silent=True))
            return False

        # Existing recruiter path: login to get fresh token.
        if signup_response.status_code == 409:
            login_response = client.post('/auth/login', json={
                'email': 'recruiter.smoke@example.com',
                'password': 'Test@12345',
            })
            if login_response.status_code != 200:
                print('Login status:', login_response.status_code)
                print('Login body:', login_response.get_json(silent=True))
                return False
            auth_payload = login_response.get_json(silent=True) or {}
        else:
            auth_payload = signup_response.get_json(silent=True) or {}

        token = auth_payload.get('session_token')
        if not token:
            print('Missing session token after signup/login')
            return False

        auth_header = {'Authorization': f'Bearer {token}'}

        # 2) Verify session
        session_response = client.get('/auth/session', headers=auth_header)
        print('Session verify status:', session_response.status_code)
        if session_response.status_code != 200:
            print('Session verify body:', session_response.get_json(silent=True))
            return False

        # 3) Analyze candidate with recruiter auth token
        analyze_payload = {
            'full_name': 'Candidate Smoke',
            'email': 'candidate.smoke@example.com',
            'phone': '9999999999',
            'college': 'Demo College',
            'graduation_year': '2026',
            'resume': (io.BytesIO(pdf_bytes), 'sample-resume.pdf'),
        }
        analyze_response = client.post(
            '/analyze',
            data=analyze_payload,
            content_type='multipart/form-data',
            headers=auth_header,
        )
        print('Analyze status:', analyze_response.status_code)
        if analyze_response.status_code != 200:
            print('Analyze body:', analyze_response.get_json(silent=True))
            return False

        analyze_json = analyze_response.get_json(silent=True) or {}
        db_payload = analyze_json.get('database', {})
        if not db_payload.get('saved'):
            print('Analyze did not persist in DB:', db_payload)
            return False

        # 4) Fetch rankings
        rankings_response = client.get('/dashboard/rankings?sort_by=score&order=desc', headers=auth_header)
        print('Rankings status:', rankings_response.status_code)
        if rankings_response.status_code != 200:
            print('Rankings body:', rankings_response.get_json(silent=True))
            return False

        rankings_json = rankings_response.get_json(silent=True) or {}
        rankings = rankings_json.get('rankings') or []
        if len(rankings) == 0:
            print('Rankings list is empty unexpectedly')
            return False

        # 5) Fetch analytics
        analytics_response = client.get('/dashboard/analytics', headers=auth_header)
        print('Analytics status:', analytics_response.status_code)
        if analytics_response.status_code != 200:
            print('Analytics body:', analytics_response.get_json(silent=True))
            return False

        analytics_json = analytics_response.get_json(silent=True) or {}
        summary = analytics_json.get('summary') or {}
        if summary.get('total_screenings', 0) <= 0:
            print('Analytics summary total_screenings is invalid:', summary)
            return False

        # 6) Logout and ensure token is no longer valid
        logout_response = client.post('/auth/logout', headers=auth_header)
        print('Logout status:', logout_response.status_code)
        if logout_response.status_code != 200:
            print('Logout body:', logout_response.get_json(silent=True))
            return False

        post_logout_session_response = client.get('/auth/session', headers=auth_header)
        print('Post-logout session status:', post_logout_session_response.status_code)
        if post_logout_session_response.status_code != 401:
            print('Post-logout session body:', post_logout_session_response.get_json(silent=True))
            return False

    print('Auth + dashboard smoke test passed successfully.')
    return True


if __name__ == '__main__':
    success = run_auth_dashboard_smoke_test()
    sys.exit(0 if success else 1)
