import re


def load_skills_database(file_path):
    """
    Load skills from a text file (one skill per line).
    Lines starting with '#' are treated as comments and skipped.
    Blank lines are also skipped.

    Parameters:
        file_path (str): Path to the skills database file (skills_db.txt)

    Returns:
        list: A list of skill strings (all lowercase)
    """
    skills = []

    try:
        with open(file_path, 'r', encoding='utf-8') as file:
            for line in file:
                line = line.strip()
                if line == '' or line.startswith('#'):
                    continue
                skills.append(line.lower())

    except Exception as e:
        print(f"[ERROR] Failed to load skills database from '{file_path}': {e}")

    return skills


def extract_skills(resume_text, skills_database):
    """
    Find which skills from the database appear in the resume text.
    Uses whole-word matching to avoid partial matches
    (e.g., 'r' won't match inside 'programming').

    Parameters:
        resume_text (str): The extracted text from the resume
        skills_database (list): List of skills to search for

    Returns:
        list: Skills that were found in the resume
    """
    text_lower = resume_text.lower()
    detected_skills = []

    for skill in skills_database:
        pattern = r'\b' + re.escape(skill) + r'\b'
        if re.search(pattern, text_lower):
            detected_skills.append(skill)

    return detected_skills


def find_missing_skills(detected_skills, skills_database):
    """
    Identify important skills that are missing from the resume.
    We compare against a curated list of commonly required skills
    (not the entire 120+ database) to keep suggestions useful.

    Parameters:
        detected_skills (list): Skills found in the resume
        skills_database (list): Full skills database (not used directly here,
                                but kept for future flexibility)

    Returns:
        list: Important skills that were NOT found in the resume
    """
    important_skills = [
        "python", "java", "javascript", "sql", "html", "css",
        "react", "git", "github", "docker", "linux",
        "machine learning", "data analysis", "pandas", "numpy",
        "rest api", "flask", "node.js",
        "aws", "mongodb", "communication", "teamwork",
        "problem solving", "agile", "unit testing"
    ]

    missing = []
    for skill in important_skills:
        if skill not in detected_skills:
            missing.append(skill)

    return missing
