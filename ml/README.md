# SkillLoop Local Fine-Tuned SLM (`skillloop`)

SkillLoop AI uses a fine-tuned `Qwen3-4B-Instruct-2507` (`Q4_K_M`, ~2.5 GB) model served locally through Ollama via `OllamaSkillIntelligenceProvider` (`@Primary` with automatic fallback to Gemini / deterministic Java extraction when Ollama is offline).

## Files in This Folder
- `skillloopai.ipynb` — Fine-tuning notebook (4 structured JSON tasks: resume skill extraction, JD parsing, live job listing intent ranking, and evidence-grounded gap diagnosis).
- `Modelfile` — Ollama manifest template for `Qwen3-4B-Instruct-2507.Q4_K_M.gguf`.
- `use_skillloop.py` — Standalone Python test script containing the exact 4 trained system prompts and verbatim `evidence_quote` anti-hallucination filter.

## Local Setup (Weights Excluded from GitHub due to 100 MB limit)
1. Install Ollama from https://ollama.com/download
2. Place `Qwen3-4B-Instruct-2507.Q4_K_M.gguf` alongside `Modelfile`.
3. Register the model once:
   ```bash
   ollama create skillloop -f Modelfile
Boot Spring Boot (./mvnw spring-boot:run) — OllamaSkillIntelligenceProvider warms up skillloop automatically at http://localhost:11434/api/chat (num_ctx: 2048, think: false).