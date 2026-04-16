import re

from pdfminer.high_level import extract_text


def extract_resume_text(file_path):
    """Extract clean text from a resume PDF file."""
    try:
        raw_text = extract_text(file_path)
        cleaned_text = re.sub(r'\s+', ' ', raw_text)
        cleaned_text = cleaned_text.strip()
        return cleaned_text
    except Exception as e:
        print(f"[ERROR] Failed to extract text from '{file_path}': {e}")
        return ""
