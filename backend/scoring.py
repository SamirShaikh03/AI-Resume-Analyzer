from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity


def calculate_resume_score(resume_text, job_description):
    """
    Calculate how well a resume matches a job description.
    Uses TF-IDF (Term Frequency - Inverse Document Frequency)
    to convert text into numerical vectors, then computes
    cosine similarity between them.

    Score of 100 = perfect match, Score of 0 = no match.

    Parameters:
        resume_text (str): Extracted text from the resume
        job_description (str): Text of the job description

    Returns:
        int: Resume score between 0 and 100
    """
    if not resume_text or not job_description:
        print("[WARNING] Empty text provided for scoring.")
        return 0

    try:
        vectorizer = TfidfVectorizer(stop_words='english')
        tfidf_matrix = vectorizer.fit_transform([resume_text, job_description])
        similarity = cosine_similarity(tfidf_matrix[0:1], tfidf_matrix[1:2])
        score = round(similarity[0][0] * 100)
        score = max(0, min(100, score))
        return score

    except Exception as e:
        print(f"[ERROR] Failed to calculate resume score: {e}")
        return 0
