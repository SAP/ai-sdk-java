## 0.X.0-SNAPSHOT

[All Release Changes](https://github.com/SAP/ai-sdk-java/releases/)

### 🚧 Known Issues

-

### 🔧 Compatibility Notes

-

### ✨ New Functionality

- [Anthropic] Added `AiCoreAnthropicClient` for `messages()` and `messagesAsync()`.
- [Orchestration] The Spring AI integration now supports SDK prompt templates via `OrchestrationChatOptions.mutate().promptTemplate(...)`, accepting both a local `PromptTemplate` (with input parameters, defaults, and JSON schema response) and a `PromptTemplate.reference()` to a template stored in the prompt registry.
- [Tabular AI Orchestration] Added `TabularOrchestrationClient` in `com.sap.ai.sdk:tabular-orchestration` for tabular predictions. Currently in beta, unstable.
- [Context Registry] Added `ContextRegistryClient` in `com.sap.ai.sdk:context-registry` for setting up tabular predictions.

### 📈 Improvements

-

### 🐛 Fixed Issues

-
