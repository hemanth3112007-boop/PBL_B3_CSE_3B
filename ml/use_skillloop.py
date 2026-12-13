"""
use_skillloop.py - talk to the fine-tuned SkillLoop model running in Ollama.

Setup (once):
  1. Install Ollama (ollama.com/download)
  2. In the unzipped skillloop_gguf_gguf folder run:  ollama create skillloop -f Modelfile
  3. pip install requests

Run:  python use_skillloop.py
"""
import json
import requests

OLLAMA_URL = "http://localhost:11434/api/chat"
MODEL_NAME = "skillloop"

# These are the exact system prompts the model was trained with.
# The model only works well when it receives the matching one.
PROMPTS = {
    "extract": 'You are SkillLoop AI. Extract ONLY skills explicitly supported by the resume text. Normalize abbreviations (e.g., K8s -> Kubernetes, PG -> PostgreSQL, JS -> JavaScript, React.js -> React). Never invent skills. Return strict JSON: {"claims":[{"skill":"string","evidence_quote":"exact short quote","confidence":0.0-1.0}]}.',
    "jd": 'You are SkillLoop AI. Parse job description text into structured skill requirements. Only include skills explicitly mentioned in the text; if none are stated, return empty arrays. Return strict JSON: {"required":["string"],"preferred":["string"],"proficiency":"BEGINNER|INTERMEDIATE|ADVANCED","experience_years":0}.',
    "rank": 'You are SkillLoop AI. Given a user\'s target company, role query (which may use abbreviations like SDE, SWE, MLE, DA, BA, SRE), and a numbered list of real open job titles, rank ONLY the genuinely relevant listing indices (best first). Reject false substring matches (e.g., "Oswestry" for "SWE" or "Training" for "AI"). Return strict JSON: {"interpreted_intent":"string","ranked_indices":[0],"rejected_reason":"short note or empty"}.',
    "diagnose": 'You are SkillLoop AI. Write a concise, evidence-grounded 2-sentence skill-gap diagnosis comparing employee claims (with verification status and freshness) against required role skills. Distinguish verified HOT skills from UNVERIFIED or DORMANT skills. Never claim an unverified skill is verified. Return strict JSON: {"explanation":"string"}.',
}


def ask(task, text):
    """Send `text` to the model using the system prompt for `task`; return parsed JSON."""
    try:
        r = requests.post(OLLAMA_URL, json={
            "model": MODEL_NAME,
            "stream": False,
            "options": {"temperature": 0.1},
            "messages": [
                {"role": "system", "content": PROMPTS[task]},
                {"role": "user", "content": text},
            ],
        }, timeout=300)
        r.raise_for_status()
    except requests.exceptions.ConnectionError:
        raise SystemExit("Could not reach Ollama. Is it installed and running?")
    except requests.exceptions.HTTPError as e:
        raise SystemExit(f"Ollama error: {e}\nDid you run: ollama create {MODEL_NAME} -f Modelfile ?")
    raw = r.json()["message"]["content"]
    try:
        return json.loads(raw)
    except json.JSONDecodeError:
        print("Model did not return valid JSON. Raw output:\n", raw)
        return None


def extract_skills(resume):
    """Extract skills from a resume and drop any claim whose quote is not in the resume."""
    result = ask("extract", resume)
    if not result:
        return []
    norm = lambda s: " ".join(s.lower().split())
    text = norm(resume)
    return [c for c in result.get("claims", []) if norm(c["evidence_quote"]) in text]


if __name__ == "__main__":
    # ---- 1. Resume skill extraction (change this text to your own resume) ----
    resume = """Priya N. | Data Engineer, Pune
- Built Airflow DAGs to load data into Snowflake; wrote transformations in dbt and PySpark.
- Containerized jobs with Docker and deployed on AWS ECS."""
    print("=== Resume skill extraction ===")
    print(json.dumps(extract_skills(resume), indent=2))

    # ---- 2. Job description parsing ----
    jd = """Backend Engineer - Stripe (Seattle, Hybrid)
Required:
- 3+ years building distributed services in Java or Go
- Strong SQL experience with PostgreSQL
Nice to have:
- Experience with Redis"""
    print("\n=== Job description parsing ===")
    print(json.dumps(ask("jd", jd), indent=2))

    # ---- 3. Job listing ranking ----
    listings = """Target Company: Rolls-Royce
Role Query: SWE
Open Listings:
0. Facilities Technician - Oswestry
1. Senior Software Engineer - Flight Controls
2. Graduate Software Developer (Embedded C++)
3. Sweetener & Catering Procurement Buyer"""
    print("\n=== Job listing ranking ===")
    print(json.dumps(ask("rank", listings), indent=2))

    # ---- 4. Skill-gap diagnosis ----
    gap = """Employee Claims:
- Go (EMPLOYER_CONFIRMED, HOT)
- Kubernetes (UNVERIFIED)
- Kafka (DORMANT - last used 3 years ago)
Required Role Skills: Go, Kubernetes, Kafka, Redis"""
    print("\n=== Skill-gap diagnosis ===")
    print(json.dumps(ask("diagnose", gap), indent=2))
