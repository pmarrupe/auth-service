# Debugging Agent Plan

## Goal
Build an automated debugging agent for a Java backend that ingests logs hourly, categorizes exceptions, identifies likely root causes, applies safe fixes, validates, and redeploys with guardrails.

## Scope
- Input: application logs (streamed or batch) every hour.
- Output: categorized exceptions, incident summaries, proposed fixes, and safe redeploys.
- Target stack: Java 17, Spring Boot service (example: this repo).
- Safety: never auto-fix or deploy without passing validation gates.
- Use an agentic framework and an LLM to assist diagnosis and patch generation.

## Assumptions
- Logs are accessible via a centralized sink (e.g., ELK, CloudWatch, Datadog).
- CI/CD pipeline supports automated builds, tests, and deployments.
- Source control with PR workflow is available.
- On-call can override or pause the agent.

## Non-goals
- Real-time sub-minute remediation.
- Fixes that require schema changes or manual approval without a safety gate.
- Modifying production data without a rollback plan.

## High-Level Architecture
1. **Ingestion**: pull hourly log batches or query by time window.
2. **Normalization**: parse, enrich (service, env, version), and de-duplicate.
3. **Classification**: categorize exceptions and cluster by signature.
4. **Diagnosis**: map to root-cause hypotheses with evidence (rule-based + LLM).
5. **Remediation**: choose from safe fix strategies (template + LLM patch).
6. **Validation**: run tests, static checks, and canary.
7. **Deployment**: deploy via CI/CD with rollback.
8. **Post-checks**: verify logs are clean and metrics recover.

## Agentic Framework & LLM
- **Framework**: LangGraph (recommended) or CrewAI for multi-step tool use.
- **LLM**: OpenAI GPT-4.1/4o, Anthropic Claude 3.5, or self-hosted Llama 3.1.
- **Model usage**:
  - Summarize incidents and propose hypotheses.
  - Map stack traces to code areas and propose safe patches.
  - Generate PR descriptions and test plans.
- **Safety mode**:
  - Default: suggest-only (no auto-commit).
  - Auto-fix enabled only after passing gating checks.

## Agent Workflow (LLM-Orchestrated)
1. **Planner**: decide tasks for this hourly batch (classify, diagnose, fix).
2. **Log Analyzer**: cluster exceptions and build incident summaries.
3. **Code Navigator**: locate candidate files via stack traces and repo search.
4. **Fix Proposer**: generate minimal patches using allowlisted templates.
5. **Verifier**: run tests, static checks, and compare error rates.
6. **Deployer**: open PR, trigger CI, deploy canary if approved.
7. **Reporter**: write audit log and metrics for the run.

## Agentic Auto-Fix Loop (Next Level)
This turns the pipeline into an agent that can propose and validate fixes.
1. **Plan**: LLM selects a playbook (template fix, config change, or PR).
2. **Act**: apply a minimal patch in a sandbox branch.
3. **Test**: run unit + targeted integration tests.
4. **Evaluate**: compare error rate and logs to baseline.
5. **Decide**: create PR or rollback; never deploy without gates.
6. **Learn**: store outcome to improve future decisions.

## Agent Tools for Code Fixing
- **Repo tools**: search, read, and diff files.
- **Patch tools**: apply safe, templated edits only.
- **Test tools**: run unit and integration suites.
- **PR tools**: open PRs with summary and test evidence.
- **Metrics tools**: fetch error rate and latency for validation.

## Guarded Fix Templates (Allowlist)
- Add null checks with safe defaults.
- Input validation with clear error response.
- Retry/backoff for idempotent external calls.
- Config tweaks for timeouts/pool sizes.
- Feature-flagging a risky code path.

## Approval Gates
- **Suggest-only** in early stages.
- Auto-create PRs only for allowlisted changes.
- Require tests + smoke checks before any deploy.
- Human approval for high-risk or non-template fixes.

## Tooling the Agent Can Use
- **Repo search**: ripgrep, repository indexer.
- **File edits**: patch application and PR creation.
- **Tests**: unit and integration test runners.
- **Deploy hooks**: CI/CD API calls for staging and canary.
- **Observability**: query metrics and logs for verification.

## Prompting & Context Strategy
- **Input context**:
  - Cluster summary, stack trace, recent deploys, relevant code snippets.
- **Guarded output**:
  - Always return: diagnosis confidence, patch plan, and risk level.
- **System constraints**:
  - No changes outside allowlisted modules.
  - No DB schema changes without human approval.

## Log Ingestion & Processing
- **Inputs**: app logs, stack traces, request IDs, release version.
- **Batch window**: last 60 minutes, sliding window (e.g., now-60m to now).
- **Parsing**: structured logs preferred; otherwise use regex patterns for Java stack traces.
- **Deduplication**: hash of (exception type + top N stack frames + message).
- **Clustering**: group by hash and frequency thresholds.

## Elasticsearch Log Storage (Recommended)
- **Structured logs**: emit JSON and align with Elastic Common Schema (ECS).
- **Index pattern**: `logs-auth-service-%{yyyy.MM.dd}` with ILM for hot/warm/cold.
- **Core fields**:
  - `@timestamp`, `service.name`, `service.version`, `environment`
  - `log.level`, `message`
  - `error.type`, `error.message`, `error.stack_trace`
  - `trace.id`, `transaction.id`, `http.method`, `http.status_code`, `url.path`
- **Mappings**:
  - `keyword`: `service.name`, `service.version`, `environment`, `error.type`
  - `text`: `message`, `error.message`, `error.stack_trace`
  - `date`: `@timestamp`

### Example Index Template (ES)
```json
{
  "index_patterns": ["logs-auth-service-*"],
  "template": {
    "settings": {
      "number_of_shards": 1,
      "number_of_replicas": 1
    },
    "mappings": {
      "properties": {
        "@timestamp": { "type": "date" },
        "service": {
          "properties": {
            "name": { "type": "keyword" },
            "version": { "type": "keyword" }
          }
        },
        "environment": { "type": "keyword" },
        "log": { "properties": { "level": { "type": "keyword" } } },
        "message": { "type": "text" },
        "error": {
          "properties": {
            "type": { "type": "keyword" },
            "message": { "type": "text" },
            "stack_trace": { "type": "text" }
          }
        },
        "trace": { "properties": { "id": { "type": "keyword" } } },
        "transaction": { "properties": { "id": { "type": "keyword" } } },
        "http": {
          "properties": {
            "method": { "type": "keyword" },
            "status_code": { "type": "integer" }
          }
        },
        "url": { "properties": { "path": { "type": "keyword" } } }
      }
    }
  }
}
```

### Spring Boot Logging Setup (Logback)
- Use a JSON encoder to emit ECS-like fields.
- Suggested dependency: `logstash-logback-encoder`.
- Configure `logback-spring.xml` to output JSON with exception stack traces.

## Exception Taxonomy
- **Client errors**: validation failures, bad input, auth errors.
- **Server errors**: null pointer, illegal state, timeouts, DB errors.
- **Infrastructure**: out of memory, disk full, connection refused.
- **Dependency failures**: external service timeouts/500s.
- **Config errors**: missing env vars, wrong endpoints.

## Diagnosis Strategy
- Map clusters to known patterns:
  - NPE -> missing null checks, missing DB row, misconfigured dependency.
  - Timeouts -> slow query, upstream latency, thread pool exhaustion.
  - DB errors -> schema mismatch, connection pool issues.
- Use code context:
  - Grep repository for stack trace frames.
  - Check recent commits in affected areas.
- Attach evidence:
  - Frequency, rate change, impacted endpoints, recent deploy.
- LLM-assisted steps:
  - Summarize root cause candidates with evidence.
  - Propose minimal patch and test plan with risk rating.

## Remediation Strategy (Safe-by-default)
- **Config fixes**: timeouts, pool sizes, feature flags (safe).
- **Small code fixes**:
  - Null checks with safe default or early return.
  - Retry/backoff for idempotent calls.
  - Boundaries on input lengths.
- **Dependency fallbacks**:
  - Circuit breaker, cached response, or graceful degradation.
- **Operational**:
  - Scale out, restart, or throttle as temporary mitigation.
- **LLM output constraints**:
  - Only propose changes that match allowlisted fix templates.
  - Require explicit change justification and test plan.

## Guardrails
- Only apply fixes in allowlisted modules or patterns.
- Require passing:
  - Unit tests and static analysis.
  - Integration tests for affected endpoints.
  - Smoke tests on staging.
- No production deploy without:
  - Canary rollout and automated rollback triggers.
  - Error rate and latency thresholds validated.
- Human approval required for high-risk changes.
- LLM must include confidence + risk rating; low confidence is suggest-only.

## CI/CD Integration
- Create a branch and PR for each fix.
- Auto-generate a change summary and test evidence.
- Deploy to staging, then canary in production.
- Roll back if metrics degrade.

## Data & Observability
- Store:
  - Exception clusters, fixes applied, outcomes.
  - Pre/post error rates and latency.
- Emit:
  - Agent metrics: fixes attempted, success rate, rollback count.
- Dashboard:
  - Hourly run summary and top exception clusters.
- LLM telemetry:
  - Prompt version, model used, and decision outcomes.

## Security & Compliance
- Redact PII in logs and stored artifacts.
- Use least-privilege access for log and repo access.
- Keep an audit trail of all auto changes.

## Failure Modes & Mitigations
- False positives: require multi-signal diagnosis + thresholds.
- Risky fixes: restrict to allowlisted changes.
- Flapping issues: backoff and avoid repeated changes.
- Bad deploy: automated rollback and alerting.
- LLM mistakes: require strict validation gates and human approval for risky changes.

## Implementation Plan
### Phase 0: Foundations
- Define log schema and ingestion pipeline.
- Build parser for Java stack traces.
- Implement basic clustering and alert summary.
- Choose LLM provider and agentic framework.

### Phase 1: Diagnosis MVP
- Map clusters to code locations.
- Build rule-based diagnosis for top 5 exceptions.
- Generate actionable reports without auto-fixing.
- Add LLM summarization and root-cause hypotheses.

### Phase 2: Safe Auto-Fix
- Implement allowlisted fix templates.
- Integrate with CI to run tests and open PRs.
- Add canary deploy with rollback.
- Add LLM-driven patch proposals constrained to templates.
- Add agentic loop (plan/act/test/evaluate/decide).

### Phase 3: Learning Loop
- Track fix outcomes and reduce false positives.
- Add anomaly detection and dependency health signals.
- Add model evaluations and prompt tuning based on outcomes.
- Add retrieval of prior fixes to improve suggestions.

## Deliverables
- Agent service (scheduler + processors + LLM orchestration).
- Exception taxonomy and rules.
- CI/CD integration and policies.
- Dashboard and audit logs.
- Prompt templates, tool policies, and model evaluation reports.

## Open Questions
- Which log sink and query method will be used?
- What test suites are mandatory for auto-fix?
- What risk level requires human approval?


