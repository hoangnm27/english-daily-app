# 3. On-device AI with a downloadable open model

Status: accepted

## Context
Gemini Nano is not available to third-party apps on the target phone (measured with ML Kit). Cloud AI would break the offline and privacy goals.

## Decision
Use MediaPipe LLM Inference with Qwen2.5-1.5B-Instruct (Apache-2.0), downloaded once. The rest of the app never depends on the AI being present.

## Consequences
- About 1.6 GB on disk; answers in a few seconds on a flagship phone.
- A small model: role-play feedback is helpful but shallow. Scripted role-plays carry the core practice.
