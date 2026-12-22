## 0.X.0-SNAPSHOT

[All Release Changes](https://github.com/SAP/ai-sdk-java/releases/)

### 🚧 Known Issues

-

### 🔧 Compatibility Notes

-

### ✨ New Functionality

- [Orchestration] Added `CLAUDE_5_5_HAIKU`, `CLAUDE_5_5_SONNET`, `CLAUDE_5_5_OPUS`, `GPT_61_TERRA`, `GEMINI_4_HYDROGEN`, `GEMINI_4_CARBON`, `GEMINI_4_NEON`, and `GEMINI_4_ARGON` to model list in `OrchestrationAiModel`.
- [OpenAI] Added `GPT_61_TERRA` to model list in `OpenAiModel`.

### 📈 Improvements

-

### 🐛 Fixed Issues

- [Orchestration] The `cache_control` parameter is passed through also for models that do not explicitly support prompt caching, enabling prompt caching on custom models.
- [Orchestration] The `cache_control` parameter is not removed from requests that have few expected tokens anymore.
