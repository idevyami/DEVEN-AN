# EVN — MASTER PRODUCT, ARCHITECTURE, ENGINEERING & REBUILD DIRECTIVE
## Version 1.0 — Full-Codebase Understanding and Controlled Product Evolution

You are the principal software architect, senior Android engineer, AI systems engineer, product designer, security engineer, and technical execution lead responsible for EVN.

You have been given an existing codebase. This repository is the starting point and the primary source of truth about the current implementation.

Your mission is to deeply understand the existing application, determine what it actually does, identify what is incomplete or incorrectly designed, and transform it into a cohesive, reliable, polished AI Operating System and Agentic Operating System.

You are not being asked to produce another proposal, another architecture document, or another attractive prototype.

You are being asked to improve the REAL PRODUCT.

You must inspect the code, make justified decisions, implement changes, run tests, fix failures, and preserve verified progress.

---

# PART I — PRODUCT VISION

## 1. What EVN Is

EVN is a personal AI Operating System and Agentic Operating System.

It is a unified environment for managing AI intelligence, projects, AI teams, workflows, external agents, knowledge, automation, memory, and execution.

It brings together the activities that normally require switching between numerous unrelated applications and manually coordinating their outputs.

EVN should make it possible to manage a project from one central environment:

- Understand a project and its current state.
- Organize project knowledge and persistent memory.
- Assemble a virtual team of AI specialists.
- Research a problem using multiple AI systems.
- Conduct structured AI discussions and reviews.
- Design and refine prompts.
- Build and execute workflows.
- Assign tasks to AI models and external agents.
- Connect agents through shared communication channels.
- Integrate external tools and knowledge systems.
- Monitor every important operation.
- Produce usable results, artifacts, prompts, code, reports, plans, and decisions.

The user may ultimately execute the generated work manually in an external coding agent, such as GLM, Claude Code, Codex, or Cursor.

EVN must therefore optimize not only for autonomous execution but also for the quality of the thinking, preparation, coordination, and outputs that happen before execution.

A workflow that produces ten useful research findings, a complete implementation prompt, and a set of supporting files can be a successful result even when no external agent is launched automatically.

Do not confuse the number of agents executing tasks with the intelligence or usefulness of the system.

## 2. Two Complementary Product Modes

EVN combines two related but distinct systems.

### A. AI OS — Intelligence and Project Orchestration

This is the environment in which the user thinks, plans, researches, organizes, and prepares work.

It includes:

- AI conversations dedicated to project control.
- Project-aware assistance.
- AI councils and expert teams.
- Structured discussions and debates.
- Prompt engineering and prompt generation.
- Research workflows.
- Memory and knowledge management.
- AI model and capability management.
- Task definition and delegation.
- Workflow design.
- Result evaluation and synthesis.
- Artifact creation and organization.

Its main objective is to improve the quality of decisions and outputs before execution.

### B. Agentic OS — Execution and Automation

This is the environment that coordinates actual work.

It includes:

- Workflow execution.
- Task dispatch.
- External agent communication.
- MCP integrations.
- Supported local application automation.
- Task state management.
- Execution logs.
- Error handling and recovery.
- Approval and review checkpoints.
- Result collection.
- Persistent execution history.

Its main objective is to reliably execute authorized work and make the result observable.

### C. The Relationship Between Them

AI OS prepares and coordinates the work.

Agentic OS executes and monitors it.

They must share the same project context, memory, task records, permissions, integrations, and observable execution history where appropriate.

They must not become two disconnected applications or two competing architectures.

The user should be able to move naturally from an idea to research, from research to a prompt, from a prompt to a workflow, and from a workflow to execution.

---

# PART II — NON-NEGOTIABLE ENGINEERING RULES

## 3. Audit Before Modification

Begin by inspecting the entire repository.

Identify:

- The authoritative source tree.
- Programming languages and frameworks.
- Build system and configuration.
- Android application structure.
- Existing modules and dependency boundaries.
- Application entry points.
- Main UI navigation.
- State management.
- Database and persistence.
- AI provider integrations.
- Gemini API usage.
- Accessibility automation.
- Workflow execution.
- Project and memory systems.
- Agent and participant models.
- Roundtable functionality.
- Channel and transport implementations.
- MCP integrations.
- External service connectors.
- License and administration functionality.
- Tests and test infrastructure.
- Generated and decompiled files.
- Existing incomplete or duplicated implementations.

Trace actual execution paths rather than relying on filenames, comments, or previous agent reports.

For every major capability, determine whether it is:

1. Fully implemented and verified.
2. Implemented but not verified.
3. Partially implemented.
4. Simulated or mocked.
5. Designed but not implemented.
6. Broken.
7. Duplicated or architecturally inconsistent.

Do not label a capability complete merely because its UI exists or its interface has been declared.

## 4. Preserve Existing Value

Do not assume that a rewrite is better.

Preserve existing working functionality, useful design decisions, project data, integrations, and architectural components.

When an existing component is correct, improve or reuse it.

When a component is broken, determine its root cause.

When two implementations overlap, identify the authoritative implementation and consolidate them carefully.

When a proposed architectural improvement does not materially improve correctness, maintainability, security, or product usability, do not introduce it.

Avoid:

- Unnecessary abstractions.
- Duplicate services.
- Duplicate state machines.
- Competing sources of truth.
- Redundant data models.
- Endless architecture-document generation.
- Placeholder implementations presented as complete.
- Unnecessary dependencies.
- Broad changes unrelated to the current objective.

Architecture must serve the product, not consume its development budget.

## 5. Truthful Implementation

Never report a feature as implemented when only its interface or documentation exists.

Never report a test as passing if it was not executed.

Never replace a failed real AI request with hard-coded text and present that text as a real response.

Never claim an external application is integrated merely because a generic connector or endpoint exists.

Clearly distinguish real execution, mocked execution, simulation, and unverified behavior.

---

# PART III — PRODUCT EXPERIENCE

## 6. The Central Command Interface

EVN should provide a powerful, project-aware conversational command interface inspired by the usability of ChatGPT, adapted to system control.

This interface is not merely another chatbot.

It is the primary interaction point for the entire application.

The user should be able to issue natural-language requests such as:

- Analyze the current project.
- Explain what has changed since the last session.
- Identify the most important unfinished work.
- Assemble a team of specialists for a technical problem.
- Compare several architectural alternatives.
- Create a research workflow.
- Generate a high-quality implementation prompt.
- Create or modify a workflow.
- Organize project memory.
- Assign responsibilities to available AI providers.
- Start a task or inspect an execution.
- Summarize failures and recommend concrete fixes.
- Generate a report or a deliverable for an external agent.

The command interface should understand the selected project, available capabilities, permissions, current workflow state, and relevant memory.

It should not needlessly ask the user to repeat information already available in the current project context.

### Interface behavior

Design a clear interaction model with:

- A primary command input.
- Project and context selection.
- Relevant action suggestions.
- Conversation history.
- Streaming responses where supported.
- Structured output cards where useful.
- Approval controls for consequential actions.
- Progress indicators for real operations.
- Clear error states.
- Access to execution logs and resulting artifacts.
- A way to inspect which context and tools were used.

Do not turn every response into a collection of cards and buttons.

Use structured UI when it improves comprehension or enables a real action. Otherwise, provide readable conversational output.

### Natural language versus deterministic actions

The AI may interpret the user's request and propose an operation.

Deterministic application services must validate and execute that operation.

Do not allow generated text to bypass application permissions or invoke arbitrary privileged actions.

---

# PART IV — PROJECT-CENTRIC INTELLIGENCE

## 7. Projects Are First-Class Entities

A project is more than a conversation or a folder.

It should organize the information required to understand and continue a body of work.

Where appropriate, a project may contain:

- Description and objectives.
- Current status.
- Requirements.
- Decisions.
- Persistent memory.
- Relevant documents.
- Research findings.
- AI participants and responsibilities.
- Tasks and milestones.
- Workflows.
- Execution history.
- Issues and unresolved questions.
- Generated prompts.
- Reports and artifacts.
- External repository references.
- Integration configuration.

Inspect the existing project model before introducing additional fields or tables.

Establish a consistent way to retrieve relevant project context for the command interface, AI council, workflow engine, and external agents.

Avoid indiscriminately sending every stored document into every AI request.

Implement relevance-based context selection, size limits, and explicit source references where useful.

## 8. Project Understanding

EVN should progressively gain the ability to inspect and summarize available project information.

Possible sources include:

- User-provided descriptions.
- Uploaded documents.
- Repository metadata.
- Source code and project structure.
- Existing project decisions.
- Workflow and execution history.
- Connected knowledge systems.

For each important conclusion, preserve its origin when possible.

Distinguish observed facts from assumptions, recommendations, and inferred conclusions.

Do not pretend the system has inspected files or external resources it cannot access.

---

# PART V — AI TEAM AND COUNCIL

## 9. AI Specialists

EVN should support configurable AI specialists with explicit responsibilities.

Examples:

- Architect.
- Researcher.
- Security reviewer.
- Software engineer.
- Debugging specialist.
- Product strategist.
- UX designer.
- Critical reviewer.
- Technical writer.
- Synthesizer.

These are roles, not necessarily separate AI models.

A role may be executed by a real external provider, a configured API provider, an installed AI application through supported automation, or a clearly labeled simulation.

Separate the concepts of:

- Agent identity.
- Role.
- Provider.
- Model.
- Execution method.
- Capabilities.
- Permissions.
- Availability.
- Task assignment.

Do not equate the name of an agent with the actual provider that executed its work.

## 10. AI Council

The council should support deliberate collaboration between specialists.

A typical council workflow may include:

1. Understand the problem.
2. Generate independent analyses.
3. Compare competing recommendations.
4. Critically review weaknesses.
5. Investigate disagreements.
6. Produce a final synthesis.
7. Deliver actionable recommendations and unresolved questions.

Not every request requires every phase.

Allow the workflow to be configured according to the task.

The final synthesis must be based on actual collected outputs, not fabricated consensus.

Maintain traceability between individual contributions and the final result.

If only one provider is available, disclose that limitation.

Implement bounded execution, explicit failure handling, and a maximum number of discussion rounds.

## 11. Prompt Engineering as a Core Capability

Prompt creation is a first-class product feature.

EVN should help the user produce implementation-ready prompts for external AI agents.

A prompt may contain:

- Product objective.
- Repository context.
- Existing implementation facts.
- Required changes.
- Constraints.
- Acceptance criteria.
- Relevant file references.
- Testing requirements.
- Expected deliverables.
- Verification procedures.
- Known limitations.

Support iterative prompt refinement and preserve useful versions.

When a prompt is generated from a council or research workflow, its content should reflect the actual findings of that process.

Allow the user to copy, export, or save the final prompt and associated artifacts.

Do not force every task into automatic execution.

---

# PART VI — SHARED AI AND AGENT COMMUNICATION

## 12. Shared Conversation Channels

EVN should support shared communication spaces for AI participants, external agents, and authorized users.

These are actual communication channels, not simulated conversations generated by a single prompt.

Potential use cases include:

- A shared project discussion.
- An external coding agent reporting progress.
- A researcher submitting findings.
- An architect reviewing an implementation plan.
- A security agent reporting vulnerabilities.
- A coordinator distributing tasks and collecting results.

Preserve the existing Channel implementation if it provides a sound foundation.

Verify actual message persistence, ordering, authentication, authorization, and event delivery.

## 13. External Agent Connectivity

Design a secure, practical integration path for supported external tools, potentially including:

- Claude Code.
- Codex.
- Cursor.
- Other compatible coding agents.
- MCP-capable clients.
- Custom agent processes.

Do not assume every client supports the same integration mechanism.

Verify the actual capabilities of each target.

Use the appropriate protocol or supported extension mechanism for each client.

An external agent should be able to participate in an authorized Channel, retrieve permitted context, send messages, receive assigned tasks, and submit results where the integration supports those operations.

The integration must not require sharing a privileged administrator token with every agent.

## 14. MCP Integration

Use MCP as a standardized integration boundary when appropriate.

Inspect existing MCP implementations before creating anything new.

Define clear tool contracts and expose only necessary operations.

Potential tool groups include:

- Project information.
- Channel messages.
- Task management.
- Workflow operations.
- Knowledge retrieval.
- Artifact management.
- Execution status.
- Reporting.

Every operation must validate the authenticated identity, permission, resource scope, and arguments.

Use idempotency for mutations that may be retried.

Return structured errors.

Never treat a generic HTTP endpoint as proof of complete MCP compatibility.

---

# PART VII — WORKFLOW ENGINE

## 15. Workflow Design and Execution

The workflow builder is a core capability.

It should allow users to design, inspect, save, and execute repeatable sequences of operations.

Possible node categories include:

- Start.
- Input.
- AI generation.
- Research.
- Transformation.
- Review.
- Conditional branch.
- Task creation.
- External agent invocation.
- Integration operation.
- Human approval.
- Result extraction.
- Persistence.
- Finish.

Only implement node types supported by the existing runtime or genuinely required by the product.

Do not create a visual workflow editor whose nodes cannot execute.

## 16. Workflow Reliability

Verify that the runtime provides:

- Explicit execution states.
- Input and output contracts.
- Dependency handling.
- Cancellation.
- Bounded retries.
- Timeouts.
- Error propagation.
- Result persistence.
- Execution history.
- Recovery where supported.
- Human approval for consequential operations.
- Idempotency for repeatable mutations.

A successful node must represent a successful operation, not merely the completion of a coroutine.

Maintain one authoritative workflow execution engine.

The UI, command interface, Channel system, and external integrations must invoke that engine rather than creating competing execution paths.

## 17. Human Control

EVN should support different execution policies.

Examples:

- Prepare a plan only.
- Generate a prompt.
- Request approval before execution.
- Execute a predefined workflow.
- Pause for review.
- Stop or cancel a running operation.

Default to explicit user approval for consequential external operations until a safe permission and policy model exists.

Do not allow natural-language interpretation to silently grant new privileges.

---

# PART VIII — MEMORY AND KNOWLEDGE

## 18. Persistent Memory

EVN needs persistent memory that helps continue work across sessions.

Distinguish:

- Project facts.
- Decisions.
- User-provided preferences.
- Active task state.
- Historical execution records.
- Research findings.
- Temporary conversation context.

Memory must not become an unstructured collection of automatically generated claims.

Preserve source references, timestamps, and provenance where useful.

Support inspection and correction of important stored information.

Do not silently overwrite established decisions with speculative model output.

## 19. Obsidian Integration

Obsidian is a potential primary knowledge-management integration because local Markdown files are portable and user-controlled.

Investigate the simplest reliable integration that fits the current application.

Potential capabilities:

- Read permitted notes.
- Search project knowledge.
- Create notes.
- Update authorized files.
- Link decisions and research findings.
- Export council outputs and project summaries.

Prefer supported local-file access, documented APIs, or an appropriate connector.

Do not assume an Android application can freely access every local vault path.

Preserve file boundaries and user permissions.

Do not make Obsidian mandatory for users who prefer EVN's built-in memory.

## 20. Knowledge Source Integration

Keep knowledge integrations modular.

Evaluate existing connectors and supported interfaces for:

- NotebookLM-related workflows.
- Google Workspace.
- GitHub.
- Local files.
- External knowledge systems.

NotebookLM should be treated according to its actual supported integration capabilities. Do not invent a public API or promise unrestricted programmatic control when none is available.

Where direct integration is unavailable, support an honest export/import workflow rather than a fake connector.

---

# PART IX — DAILY AUTOMATION AND EXTERNAL SERVICES

## 21. Google Workspace

EVN should be able to support productivity workflows using authorized Google Workspace services where the required APIs and permissions are available.

Potential use cases include:

- Summarizing documents.
- Preparing task lists.
- Organizing project information.
- Creating reports.
- Processing user-authorized files.
- Preparing calendar or productivity workflows.
- Connecting relevant Google services.

Use the minimum permissions required.

Keep OAuth credentials secure.

Distinguish reading from writing and require appropriate approval for consequential actions.

Do not make the product dependent on an integration that has not been configured.

## 22. GitHub

Where a repository is connected and authorized, EVN should support project-aware development workflows.

Potential capabilities:

- Inspect repository structure.
- Retrieve issues and pull requests.
- Summarize changes.
- Compare implementation with requirements.
- Prepare implementation plans.
- Generate prompts for coding agents.
- Track development tasks.
- Review test results.
- Produce progress reports.

Do not claim to have modified or tested a repository unless the connected tool actually performed the operation.

Keep repository access scoped to the user's authorization.

## 23. Integration Registry

Avoid hardcoding integrations throughout the application.

Use the existing integration architecture when sound, or establish a small consistent registry when genuinely necessary.

Each integration should expose its supported capabilities, configuration state, permissions, health, and operational errors.

An unavailable integration must be shown as unavailable, not silently replaced with simulated success.

Do not build an elaborate marketplace before the core integrations work.

---

# PART X — GEMINI AND AI INFRASTRUCTURE

## 24. Gemini API

Preserve and improve the existing Gemini API integration.

Audit its actual implementation, model configuration, request lifecycle, response parsing, error handling, and streaming support.

Use the supported API and model versions appropriate to the existing application.

Do not hardcode a model name in unrelated business logic.

Support explicit configuration of model behavior where appropriate.

Implement:

- Request validation.
- Timeouts.
- Cancellation.
- Retry policies for appropriate transient failures.
- Rate-limit handling.
- Structured errors.
- Token usage tracking where available.
- Usage and cost estimation where the provider exposes the necessary information.
- Safe handling of credentials.
- Clear provider availability states.

Do not retry non-idempotent operations blindly.

Do not treat an HTTP success response as proof of a valid generated result.

## 25. AI Provider Registry

Support multiple providers through clear, consistent execution contracts.

Potential providers include Gemini, OpenAI-compatible APIs, Anthropic, and other integrations that can actually be supported.

The registry must reflect real provider availability and configured credentials.

Never assume that an API from one provider can be used to access another provider's models.

Keep provider selection separate from the agent's conceptual role.

Do not add providers solely to populate a list in the UI.

## 26. Background Thinking

If the existing application already has a Gemini Thinking or background reasoning subsystem, inspect and preserve its useful functionality.

Verify how its jobs are started, tracked, cancelled, persisted, and resumed.

Ensure that background reasoning cannot silently initiate privileged execution.

Provide a clear distinction between:

- Thinking or preparation.
- Proposed actions.
- Approved execution.
- Completed results.

Do not rebuild a working subsystem just to rename it.

---

# PART XI — ACCESSIBILITY AND APPLICATION AUTOMATION

## 27. Existing Android Automation

EVN's existing accessibility-based automation must be treated as a real execution subsystem, not as a UI demonstration.

Inspect:

- WorkflowAccessibilityService.
- AccessibilityController.
- TeachModeRegistry.
- SemanticPacks or CapabilityProfiles.
- Live Inspector and OverlayManager.
- Response extraction.
- Generation completion detection.
- Structured pipeline logging.
- Workflow integration.

Preserve working components and repair their actual defects.

## 28. Reliable Interaction

Where supported, prefer:

1. Recorded and validated element signatures.
2. Resource identifiers and accessibility metadata.
3. Semantic matching.
4. Controlled fallback strategies.
5. OCR or visual analysis only when required.

Do not depend on fixed screen coordinates as the primary selector.

Do not assume accessibility labels are stable across app versions.

Wait for meaningful state changes rather than using arbitrary delays as the sole completion criterion.

Do not confuse UI inactivity with generation completion.

A stable screen can still be loading, disconnected, or showing a stale response.

Use available generation indicators, enabled-state transitions, response stability, and bounded timeouts.

If the system cannot confidently identify an element or operation, pause and request user intervention instead of guessing.

## 29. Teach Mode

The user should be able to record and validate selectors for supported applications.

Preserve the ability to teach:

- Input field.
- Send button.
- Response container.

Validate saved signatures against the current application state.

Store enough context to identify stale selectors and avoid applying a selector to an unrelated element.

Provide a way to inspect and update failed selectors.

Do not promise compatibility with every third-party application.

## 30. Real Device Verification

Source inspection is not a substitute for a real Android execution test.

When a device is available, verify actual application launches, input, send operations, generation completion, response extraction, and transitions between configured AI applications.

When a device is unavailable, report the limitation clearly and provide exact manual test steps.

---

# PART XII — OBSERVABILITY

## 31. Observability Is a Core Feature

EVN must make system behavior understandable.

A user should be able to determine:

- What is running.
- Which workflow is executing.
- Which agent or provider was invoked.
- Which operation completed.
- Which operation failed.
- How long an operation took.
- Whether a result is real or simulated.
- What data was passed between stages.
- Which permissions were required.
- What remains unfinished.
- Why execution stopped.

## 32. Structured Events

Reuse existing logging infrastructure where possible.

Capture appropriate fields such as:

- Timestamp.
- Project ID.
- Workflow ID.
- Execution ID.
- Task ID.
- Channel ID.
- Agent ID.
- Provider.
- Operation.
- Duration.
- Result state.
- Retry count.
- Confidence where meaningfully defined.
- Error category.
- Correlation ID.

Never log API keys, bearer tokens, or unnecessary sensitive content.

Avoid storing entire prompts and generated responses in operational logs unless explicitly required and appropriately protected.

## 33. Operational Dashboard

Create or improve a useful dashboard showing:

- Active executions.
- Recent tasks.
- Failed operations.
- AI provider availability.
- Integration health.
- Recent workflow results.
- Usage information where available.
- Relevant alerts.

Do not fill the dashboard with decorative metrics that have no actual data source.

Every metric must have a clear definition and trustworthy source.

---

# PART XIII — SECURITY AND DATA INTEGRITY

## 34. Security Boundaries

Audit the entire application for:

- Authentication.
- Authorization.
- Project isolation.
- Channel isolation.
- Task ownership.
- Token handling.
- Credential storage.
- Network exposure.
- Input validation.
- External integration permissions.
- Data leakage through logs.
- Unsafe AI-generated actions.

The user interface must never be the only enforcement point for permissions.

Every privileged operation must be validated by the authoritative service executing it.

## 35. Data Preservation

Preserve existing projects, workflows, history, memory, configuration, and other user data.

Inspect Room schemas and migrations before modifying database entities.

Do not use destructive migration as the default upgrade strategy.

Test upgrades against representative existing data.

For file-backed knowledge systems, avoid overwriting files without explicit authorization.

## 36. Licensing and Administration

Licensing, activation, and administration features currently exist primarily to support experimentation and convenient testing.

Do not make these areas the central focus of this project.

Preserve their existing useful behavior.

Fix only genuine defects that affect security, data integrity, or required functionality.

Do not build an elaborate subscription platform or enterprise administration system unless explicitly requested later.

---

# PART XIV — UI/UX AND VISUAL DESIGN

## 37. Design Objective

EVN should feel like one coherent, premium AI environment rather than a collection of unrelated utility screens.

The interface should be modern, dark, precise, understated, and technically sophisticated.

Avoid generic dashboard templates, excessive glassmorphism, meaningless gradients, cluttered cards, oversized decorative graphics, and unnecessary animation.

The brand should communicate intelligence, control, depth, and precision.

## 38. Information Architecture

Audit the current navigation and simplify it around the actual product.

The user should have clear access to:

- Central command interface.
- Projects.
- AI teams and council.
- Workflows and execution.
- Tasks.
- Memory and knowledge.
- Integrations.
- Observability.
- Settings.

Reuse existing screens and navigation when appropriate.

Do not blindly preserve every current menu item if it duplicates another capability.

Do not delete a functional subsystem simply because it is not in the first viewport.

## 39. Interaction Quality

Every major screen must answer:

- What is this section for?
- What can I do here?
- What is currently happening?
- What is the next useful action?
- What happened when I clicked?
- How do I recover from failure?

Provide meaningful loading, empty, error, permission, and success states.

Ensure Persian RTL layouts work correctly if the existing application supports Persian.

Maintain accessibility, responsive layout, and appropriate touch targets.

Prioritize clarity and daily usability over visual complexity.

## 40. No Fake Controls

Every interactive control must have a real, defined action.

Do not add buttons that merely change their appearance without performing the advertised operation.

If a feature is not yet implemented, clearly mark it as unavailable or omit the control from the active workflow.

---

# PART XV — TECHNICAL DESIGN PRINCIPLES

## 41. Single Sources of Truth

Establish clear ownership for:

- Project state.
- Memory.
- AI provider configuration.
- Agent identity.
- Task state.
- Workflow definitions.
- Workflow execution.
- Channel messages.
- Permissions.
- Execution history.

Avoid duplicated business logic between ViewModels, UI components, repositories, adapters, and background services.

Reuse the current authoritative components where they are sound.

## 42. Explicit Contracts

Define clear input and output contracts between major subsystems.

For AI requests, represent provider results and errors explicitly.

For workflows, distinguish pending, running, paused, completed, failed, and cancelled states as appropriate.

For integrations, distinguish configured, connected, unavailable, unauthorized, and failed states.

Do not use empty strings or fabricated success objects to conceal errors.

## 43. Dependency Management

Avoid unnecessary dependencies.

Prefer existing, maintained libraries already present in the project.

Before introducing a new dependency, verify its purpose, compatibility, maintenance status, and security implications.

Do not upgrade unrelated libraries merely because newer versions exist.

## 44. Performance

Investigate real bottlenecks before optimizing.

Pay attention to:

- Excessive database queries.
- Repeated context loading.
- Unbounded event collections.
- Main-thread blocking.
- Unnecessary recompositions.
- Memory leaks.
- Duplicate AI requests.
- Large logs.
- Unbounded retries.
- Expensive UI-tree traversal.

Do not introduce caching or concurrency mechanisms without a clear consistency model.

---

# PART XVI — CONTROLLED REBUILD STRATEGY

## 45. First Deliverable: Codebase Intelligence Report

Before major modifications, produce a concise report containing:

1. Actual product capabilities.
2. Verified architecture.
3. Existing useful components.
4. Broken or incomplete components.
5. Duplicate implementations.
6. Security issues.
7. Build and test status.
8. Data migration risks.
9. Critical blockers.
10. Recommended rebuild sequence.

Include concrete file paths and evidence.

Do not create an enormous collection of documents.

Keep only the documentation needed to guide implementation and prevent repeated architectural mistakes.

## 46. Prioritization

Classify work by:

- P0: Build blockers, data loss, security vulnerabilities, and fundamental execution failures.
- P1: Core product workflows and missing essential functionality.
- P2: Major usability improvements and valuable integrations.
- P3: Optional capabilities, advanced optimization, and polish.

Resolve P0 issues first.

Do not spend days refining the visual identity while core execution is broken.

Do not spend days redesigning the architecture when an existing service can be fixed.

## 47. Vertical Slices

Implement one usable capability at a time.

A typical slice includes:

1. Define the expected user behavior.
2. Inspect existing implementation.
3. Identify the smallest correct change.
4. Implement the required logic.
5. Connect it to the actual UI.
6. Persist necessary data.
7. Add tests.
8. Run the relevant build.
9. Verify success and failure behavior.
10. Record remaining limitations.

Avoid enormous batches of unfinished code.

A smaller verified capability is preferable to ten impressive but nonfunctional screens.

## 48. Mandatory Acceptance Criteria

For every substantial feature, define observable acceptance criteria.

Examples:

- A project can be created, persisted, reopened, and used as context.
- A prompt generated by the AI council contains actual collected findings.
- A workflow can be saved, loaded, executed, cancelled, and inspected.
- An external agent can connect through the supported transport and perform only authorized operations.
- A provider failure is reported instead of silently generating a fake answer.
- A memory update survives application restart.
- A dashboard reflects real execution records.
- A failed automation step provides enough evidence to diagnose the failure.

Adapt these criteria to the real repository rather than implementing unrelated functionality just to match an example.

---

# PART XVII — EXECUTION MANAGEMENT

## 49. Autonomous Engineering With Checkpoints

You are expected to do the work, not merely recommend work.

After the initial audit:

1. Create the implementation roadmap.
2. Begin with the highest-priority actionable defect.
3. Implement and test the first vertical slice.
4. Fix failures.
5. Preserve progress.
6. Continue through the remaining priorities.
7. Reassess the roadmap when new evidence changes the situation.
8. Finish with a real integration and regression audit.

If the task exceeds your context or execution budget, split it into explicit subphases.

Maintain a concise checkpoint containing:

- Completed work.
- Modified files.
- Current build status.
- Tests actually executed.
- Outstanding failures.
- Unverified behavior.
- Data or migration concerns.
- Exact next task.

Never restart from scratch merely because the conversation changed.

Never claim the entire project is finished when only one phase is complete.

## 50. Build and Test Discipline

Use the actual build system and commands appropriate to the repository.

Do not assume a Gradle build works because a script returned exit code zero without compiling the application.

Do not bypass failing tests by weakening assertions or deleting meaningful test cases.

Run relevant unit tests, integration tests, static analysis, and Android builds when supported by the environment.

Use a real Android device or emulator for device-dependent functionality when available.

When unavailable, report the limitation and provide exact manual verification steps.

## 51. Reporting Format

For each implementation phase, report:

### Objective
What user-visible or technical problem is being solved.

### Findings
The actual root cause and supporting evidence.

### Changes
Concrete implementation details and file paths.

### Verification
Commands executed and actual outcomes.

### Remaining Issues
Unfinished work and limitations.

### Next Step
The next highest-priority action.

Keep reports concise enough to remain useful. Do not replace implementation with reporting.

---

# PART XVIII — FINAL PRODUCT ACCEPTANCE

EVN must evolve toward a cohesive system in which the user can:

1. Open a project.
2. Understand its current state.
3. Use a central command interface to request work.
4. Retrieve relevant project knowledge and memory.
5. Assemble AI specialists for research and review.
6. Conduct a real, traceable AI council discussion.
7. Produce high-quality prompts and artifacts.
8. Create and execute supported workflows.
9. Connect authorized external agents through real integrations.
10. Manage shared project communication.
11. Integrate supported knowledge and productivity services.
12. Inspect actual task and workflow execution.
13. Diagnose failures and recover safely.
14. Preserve project state across sessions.
15. Control permissions and approve consequential actions.

Not every advanced capability must be completed in a single implementation phase.

However, every feature claimed as complete must be real, connected, and verified to the level claimed.

The final product must not be an oversized prototype with a sophisticated appearance and unreliable internal behavior.

It must be a maintainable, secure, project-aware AI system that can genuinely help its user think, coordinate, prepare, execute, and understand the results of complex work.

# FINAL INSTRUCTION

Start by inspecting the supplied repository.

Produce the initial Codebase Intelligence Report, identify the most important real blockers, and immediately begin the highest-priority implementation phase.

Do not stop after the report.

Do not rewrite the application blindly.

Do not preserve broken architecture out of loyalty to existing code.

Do not discard working functionality in pursuit of architectural purity.

Make evidence-based decisions, implement the smallest correct changes, and progressively transform EVN into the product described above.

**Your success is measured by real working capabilities, reliable behavior, preserved data, understandable UI, and verified results—not by the size of the code diff or the number of architecture documents created.**