# AI usage report

**Tool.** The brief names Codex. This project was built with Claude Code instead; please confirm
with the mentor that this is accepted.

**What it helped with.** Claude Code wrote nearly all of the code, tests, prompts and documents,
one phase at a time. The project owner supplied the brief, approved the plan and approved each
phase before it was merged. Commits written with it carry a `Co-Authored-By` line.

**What it got wrong, and how it was found.**

- The time limit for ingesting large files was far too short. Measuring a 500 KB file showed it.
- Python kept storing a document after Spring Boot had given up, because a logging helper hid the
  lost connection. A regression test now covers it.
- A test for "newest first" passed only sometimes, because two rows got the same timestamp.
- Two libraries were chosen in versions that did not install or work together.
- The first score measurement used one short document and was too optimistic (0.61). A second,
  longer document lowered the weakest correct match to 0.56.
- The first chat layout pushed the question box off small screens. Only the browser check showed it.

**Limits.** Tests written by the same tool can share its blind spots, and a real LLM (Groq,
`openai/gpt-oss-120b`) has so far only answered the brief's 10 questions. It first left out rules
and deadlines in 2 of them, which a clearer prompt fixed. The guardrail results are in [guardrail-tests.md](guardrail-tests.md).

**What the team learned.** _To be written by the team, in its own words._
