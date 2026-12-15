## 0.X.0-SNAPSHOT

[All Release Changes](https://github.com/SAP/ai-sdk-java/releases/)

### 🚧 Known Issues

-

### 🔧 Compatibility Notes

-

### ✨ New Functionality

- [Anthropic] Added `AiCoreAnthropicClient` for `messages()`.
- [Orchestration] The Spring AI integration now supports SDK prompt templates via `OrchestrationChatOptions.mutate().promptTemplate(...)`, accepting both a local `PromptTemplate` (with input parameters, defaults, and JSON schema response) and a `PromptTemplate.reference()` to a template stored in the prompt registry.
- [TabPFN] Added `TabPFN` foundation models support (classification and regression of tabular data).

### 📈 Improvements

-

### 🐛 Fixed Issues

-
