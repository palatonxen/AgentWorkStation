# Real Agent Runtime TODO

Phase 2 keeps the old MiniDynamicAgent loop only as a legacy compatibility path.
It is not a valid acceptance test for the real Spring AI Alibaba Agent Framework
or Graph runtime.

TODO for the next phases:

- Delete or fully migrate `MiniDynamicAgentTests`.
- Delete the embedded `FakeLlmClient` test double.
- Replace JSON text `toolCall` assertions with Spring AI `ToolCallback` and
  `ToolCallingManager` integration tests.
- Treat Graph/Agent Framework tests that call a real DashScope model with
  `AI_DASHSCOPE_API_KEY` as the only Agent/LLM/Tool Calling acceptance path.
