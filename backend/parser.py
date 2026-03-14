import re
from pdfminer.high_level import extract_text


def extract_resume_text(file_path):
    """
    Extract text from a PDF resume file.

    Parameters:
        file_path (str): Path to the PDF file

    Returns:
        str: Extracted text from the PDF, or empty string if extraction fails
    """
    try:
        raw_text = extract_text(file_path)
        cleaned_text = re.sub(r'\s+', ' ', raw_text)
        cleaned_text = cleaned_text.strip()
        return cleaned_text

    except Exception as e:
        print(f"[ERROR] Failed to extract text from '{file_path}': {e}")
        return ""
