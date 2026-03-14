# AI Resume Analyzer

## 1. Project Overview
AI Resume Analyzer is a client-server application that automates resume screening against a target job description.

The system has two main parts:
- Android app for resume upload and result visualization.
- Python Flask backend for resume parsing, skill extraction, match scoring, and suggestions.

The goal is to reduce manual screening time and provide consistent, data-driven shortlisting support.

## 2. Problem Statement
Manual resume screening is time-consuming and subjective. Recruiters and faculty evaluators often review many resumes in limited time, which can lead to:
- Inconsistent evaluation criteria.
- Missed skill signals in large text documents.
- Slow shortlisting and delayed decision-making.

This project addresses these issues by introducing a repeatable AI-assisted screening flow.

## 3. Solution Summary
The solution accepts a resume file, extracts text, compares it with a job description, detects known skills, identifies missing important skills, and returns:
- Resume match score (0-100)
- Detected skills
- Missing skills
- Improvement suggestions

## 4. Key Features
### Android Application
- Splash, dashboard, upload, and result screens.
- Resume selection from device storage.
- API upload with progress state handling.
- Result display with:
  - Animated score indicator
  - Detected and missing skill chips
  - Suggestion cards
- Export result as PDF report.
- Local caching of latest analysis using SharedPreferences.

### Backend API
- REST API endpoint for analysis (`POST /analyze`).
- Resume text extraction from PDF.
- Skills detection using curated skills database.
- Resume-job similarity scoring using TF-IDF + cosine similarity.
- Missing skill detection and recommendation generation.

## 5. Technology Stack
### Mobile (Android)
- Java
- Android SDK 34 (min SDK 24)
- Material Design components
- Retrofit + OkHttp + Gson
- Lottie (UI animations)

### Backend (Python)
- Python + Flask
- Flask-CORS
- pdfminer.six (PDF parsing)
- scikit-learn (TF-IDF, cosine similarity)
- NLTK

### Data Files
- `dataset/skills_db.txt`: skill vocabulary used for detection.
- `dataset/job_description.txt`: target role/job profile text.

## 6. System Architecture
```text
+----------------------+           HTTP multipart upload           +-----------------------+
| Android App          |  -------------------------------------->  | Flask Backend         |
| (Java + Retrofit)    |                                           | (Python)              |
+----------------------+                                           +-----------------------+
          |                                                                   |
          | Display score, skills, suggestions                                | Parse resume text
          | Save latest result locally                                        | Extract skills
          | Export report PDF                                                  | Compute match score
          |                                                                   | Generate suggestions
          |                                                                   v
          |                                                         +-----------------------+
          +---------------------------------------------------------| Dataset Files         |
                                                                    | skills_db.txt         |
                                                                    | job_description.txt   |
                                                                    +-----------------------+
```

## 7. End-to-End Workflow
1. User selects a resume in the Android app.
2. App uploads file to backend using multipart request (`resume` form field).
3. Backend validates file and stores it in `backend/uploads/`.
4. Backend extracts text from resume.
5. Backend loads skills and job description from `dataset/`.
6. Backend computes:
   - Detected skills
   - Missing important skills
   - Resume match score
   - Suggestions
7. Backend returns JSON response.
8. Android app shows result and allows PDF export.

## 8. Repository Structure
```text
AI-Resume-Analyzer/
|-- android-app/
|   |-- app/src/main/java/com/example/resumeanalyzer/
|   |   |-- MainActivity.java
|   |   |-- UploadActivity.java
|   |   |-- ResultActivity.java
|   |   |-- SplashActivity.java
|   |   |-- network/
|   |   |   |-- RetrofitClient.java
|   |   |   |-- ResumeApi.java
|   |   |-- model/
|   |       |-- AnalysisResult.java
|   |-- app/src/main/res/
|   |-- app/src/main/AndroidManifest.xml
|
|-- backend/
|   |-- app.py
|   |-- parser.py
|   |-- skills_extractor.py
|   |-- scoring.py
|   |-- requirements.txt
|   |-- uploads/
|
|-- dataset/
|   |-- job_description.txt
|   |-- skills_db.txt
```

## 9. Prerequisites
- Python 3.9+
- Android Studio (latest stable recommended)
- Android SDK 34
- Java 8+ toolchain for Android module
- Internet access between app and backend on local network/emulator

## 10. Backend Setup and Run
From project root:

```bash
cd backend
python -m venv .venv
```

### Windows PowerShell
```powershell
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python app.py
```

### macOS/Linux
```bash
source .venv/bin/activate
pip install -r requirements.txt
python app.py
```

Backend starts at:
- `http://0.0.0.0:5000`

## 11. Android Setup and Run
1. Open `android-app` in Android Studio.
2. Let Gradle sync complete.
3. Verify backend is running.
4. Configure API base URL in `RetrofitClient.java`:
   - Emulator: `http://10.0.2.2:5000/`
   - Physical device: `http://<your-pc-ip>:5000/`
5. Run the app on emulator or device.

Note:
- App manifest uses cleartext traffic (`usesCleartextTraffic=true`) for local HTTP development.

## 12. API Specification
### Endpoint
- `POST /analyze`

### Request
- Content type: `multipart/form-data`
- Field name: `resume`
- Supported by backend: PDF only (`.pdf`)

### Success Response (200)
```json
{
  "resume_score": 78,
  "detected_skills": ["python", "sql", "flask"],
  "missing_skills": ["docker", "aws"],
  "suggestions": [
    "Consider adding these skills to your resume: docker, aws.",
    "Add a link to your GitHub profile to showcase your projects."
  ]
}
```

### Error Response (400)
```json
{
  "error": "Only PDF files are allowed."
}
```

## 13. Core Methodology
### Resume Parsing
- `pdfminer.six` extracts raw text from uploaded PDF.
- Text is cleaned using whitespace normalization.

### Skill Extraction
- Skills database is loaded from `skills_db.txt`.
- Regex whole-word matching detects skills present in resume text.

### Resume Scoring
- TF-IDF vectors are built for:
  - Resume text
  - Job description text
- Cosine similarity is computed.
- Similarity is mapped to score range 0-100.

### Missing Skills and Suggestions
- A curated list of important skills is compared against detected skills.
- Suggestions are generated using:
  - Score threshold
  - Missing skills count
  - Static resume quality tips

## 14. Current Limitations
- Backend currently accepts only PDF, while Android picker also allows DOC/DOCX.
- Skill extraction is keyword-based and does not use contextual NLP models.
- Single static job description file is used (no multi-role management UI/API yet).
- No authentication, user accounts, or role-based access control.
- No database persistence for historical analytics (mobile keeps only latest result + count locally).

## 15. Recommended Improvements
- Add DOC/DOCX parsing support in backend.
- Support multiple job descriptions and role selection in app.
- Improve skill extraction with named-entity/context-aware NLP.
- Add admin panel and persistent storage for analysis history.
- Add test coverage (backend unit tests and Android instrumentation tests).
- Add HTTPS and token-based API security for production deployment.

## 16. Troubleshooting
### App cannot connect to backend
- Ensure Flask server is running on port 5000.
- Recheck base URL in Android Retrofit client.
- For device testing, confirm both device and PC are on same network.

### "Only PDF files are allowed" error
- Backend currently validates only PDF files.
- Upload a PDF resume, or extend backend file parser for DOC/DOCX.

### Empty or failed extraction
- Some PDF files are image-only scans.
- Use text-based PDFs or add OCR support.

## 17. Security and Privacy Notes
- Resume files are sensitive personal data.
- Do not use production candidate data in unsecured local environments.
- Add encryption, secure transport (HTTPS), and strict retention policy before production use.

## 18. Project Status
This project is a functional academic prototype with a complete Android-to-backend analysis pipeline, suitable for demonstration, learning, and further enhancement toward production standards.
