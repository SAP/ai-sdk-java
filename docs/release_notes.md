## 0.X.0-SNAPSHOT

[All Release Changes](https://github.com/SAP/ai-sdk-java/releases/)

### 🚧 Known Issues

-

### 🔧 Compatibility Notes

- [Orchestration] `LlamaGuardFilter` is deprecated. Use `GraniteGuardianFilter` instead. Configure categories (`harm`, `violence`, `jailbreak`, `socialBias`, `profanity`, `sexualContent`, `unethicalBehavior`) via `GraniteGuardian41Categories` and retrieve filter details from caught exceptions via `OrchestrationFilterException.getGraniteGuardian41()`.

  | Aspect | Before | After |
  | --- | --- | --- |
  | Filter class | `LlamaGuardFilter` | `GraniteGuardianFilter` |
  | Filter class | `new LlamaGuardFilter().config(LlamaGuard38b.create());` | `new GraniteGuardianFilter().config(GraniteGuardian41.create().categories(GraniteGuardian41Categories.create()));` |
  | Exception accessor | `e.getLlamaGuard38b()` | `e.getGraniteGuardian41()` |

- [OpenAI] Upgraded to API version `5.12.1`. Due to breaking changes in the OpenAI SDK API, migration is needed.
  Refer to the [migration guide](http://todo.todo) for details.

### ✨ New Functionality

- [Anthropic] Added `AiCoreAnthropicClient` for `messages()` and `messagesAsync()`.
- [Orchestration] The Spring AI integration now supports SDK prompt templates via `OrchestrationChatOptions.mutate().promptTemplate(...)`, accepting both a local `PromptTemplate` (with input parameters, defaults, and JSON schema response) and a `PromptTemplate.reference()` to a template stored in the prompt registry.
- [TabPFN] Added `TabPFN` foundation models support (classification and regression of tabular data).
- [Orchestration] Added `GraniteGuardianFilter` for input and output content filtering using IBM Granite Guardian 4.1.
- [Tabular AI Orchestration] Added `TabularOrchestrationClient` in `com.sap.ai.sdk:tabular-orchestration` for tabular predictions. Currently in beta, unstable.
- [Context Registry] Added `ContextRegistryClient` in `com.sap.ai.sdk:context-registry` for setting up tabular predictions.
- [Orchestration] Added `CLAUDE_5_5_HAIKU`, `CLAUDE_5_5_SONNET`, `CLAUDE_5_5_OPUS`, `GPT_61_TERRA`, `GEMINI_4_HYDROGEN`, `GEMINI_4_CARBON`, `GEMINI_4_NEON`, and `GEMINI_4_ARGON` to model list in `OrchestrationAiModel`.
- [OpenAI] Added `GPT_61_TERRA` to model list in `OpenAiModel`.

### 📈 Improvements

-

### 🐛 Fixed Issues

- [Orchestration] The `cache_control` parameter is passed through also for models that do not explicitly support prompt caching, enabling prompt caching on custom models.
- [Orchestration] The `cache_control` parameter is not removed from requests that have few expected tokens anymore.
