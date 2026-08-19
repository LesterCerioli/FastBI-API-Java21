# FastBI API — Business Intelligence Platform

A production-ready Business Intelligence API built in Go 1.26 with Fiber v2. Combines an autonomous AI analytics engine, real-time event streaming infrastructure, KPI management, accounting workflows, and multi-database support — all without LLM dependencies.

---

## Table of Contents

1. [System Architecture](#system-architecture)
2. [Real-time Streaming Infrastructure](#real-time-streaming-infrastructure)
3. [AI Intelligence Engine](#ai-intelligence-engine)
4. [Custom Dashboards](#custom-dashboards)
5. [Report Lifecycle & Review Workflow](#report-lifecycle--review-workflow)
6. [Report Template System](#report-template-system)
7. [Template Library, Versioning & Cloning](#template-library-versioning--cloning)
8. [Export & Rendering](#export--rendering)
9. [Client Database Connections](#client-database-connections)
10. [API Reference](#api-reference)
11. [Billing (Stripe Subscriptions)](#billing-stripe-subscriptions)
12. [Database Schema](#database-schema)
13. [File Structure](#file-structure)
14. [Testing](#testing)
15. [Configuration](#configuration)
16. [Deployment](#deployment)

---

## System Architecture

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                           Presentation Layer                                  │
│         REST API  ·  SSE Streams  ·  Swagger UI  ·  Scheduled Jobs          │
└────────────────────────────────┬─────────────────────────────────────────────┘
                                 │
                ┌────────────────┼────────────────┐
                ▼                ▼                ▼
┌───────────────────┐  ┌──────────────────┐  ┌───────────────────────┐
│  Real-time Event  │  │  AI Intelligence │  │  Business Services    │
│  Streaming Layer  │  │  Engine (ReAct)  │  │  KPI · Accounting ·   │
│                   │  │                  │  │  Sales · Gross Margin │
│  EventBus (pub/   │  │  Planner ·       │  │  Reports · ML Models  │
│  sub)  ·  SSE    │  │  Reasoner ·      │  │                       │
│  Manager ·        │  │  Executor · RAG  │  │                       │
│  Pipelines ·      │  │  Anomaly Det. ·  │  │                       │
│  Metrics ·        │  │  Root Cause ·    │  │                       │
│  RabbitMQ         │  │  Behavioral Mem. │  │                       │
└────────┬──────────┘  └────────┬─────────┘  └──────────┬────────────┘
         │                      │                        │
         └──────────────────────┴────────────────────────┘
                                │
                                ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                            Data Layer                                         │
│   PostgreSQL (primary)  ·  MySQL  ·  SQL Server  ·  Oracle  ·  RabbitMQ     │
└──────────────────────────────────────────────────────────────────────────────┘
```

---

## Real-time Streaming Infrastructure

The streaming layer is built on a plug-and-play architecture. Each module independently connects to the central EventBus without modifying any existing service.

### Architecture

```
                        ┌─────────────────┐
         Publishers     │    EventBus      │    Subscribers
    ──────────────────► │  (channel-based  │ ──────────────────►
    KPI LISTEN/NOTIFY   │   pub/sub)       │   SSE Clients
    Anomaly Detector    │                  │   Pipeline Workers
    Metrics Middleware  │  Topics:         │   Report Consumers
    Report Jobs         │  · kpi           │
    Pipeline Results    │  · anomaly       │
                        │  · metrics       │
                        │  · pipeline.<id> │
                        │  · report.<id>   │
                        │  · all           │
                        └─────────────────┘
                                │
                        ┌───────┴────────┐
                        ▼                ▼
               ┌─────────────┐  ┌─────────────────┐
               │ SSEManager  │  │  RabbitMQ Broker │
               │ per-client  │  │  (distributed    │
               │ streams     │  │   analytics)     │
               └─────────────┘  └─────────────────┘
```

### Event Envelope

Every event published to the bus shares a common structure:

```json
{
  "id": "uuid-v4",
  "topic": "kpi",
  "type": "kpi.updated",
  "payload": { ... },
  "timestamp": "2026-05-30T10:00:00Z",
  "tenant_id": "org-uuid"
}
```

**Event types:** `kpi.created` · `kpi.updated` · `kpi.deleted` · `anomaly.detected` · `pipeline.result` · `report.progress` · `report.completed` · `metric.tick`

### Phase 1 — Global Event Stream

Any authenticated client can subscribe to the full event bus or filter by topic.

```
GET /api/v1/stream/events?topics=kpi,anomaly   # SSE — filtered stream
GET /api/v1/stream/health                      # active connections + registered topics
```

**SSE connection example (JavaScript):**
```js
const es = new EventSource('/api/v1/stream/events?topics=kpi,anomaly', {
  headers: { Authorization: 'Bearer <token>' }
});
es.addEventListener('kpi.updated', e => console.log(JSON.parse(e.data)));
```

### Phase 2 — Live KPI Dashboards

KPI events are emitted automatically via a **PostgreSQL LISTEN/NOTIFY trigger** installed at startup — no changes to the existing KPI controller are required.

```
GET /api/v1/stream/kpis          # SSE — all KPI change events
GET /api/v1/stream/kpis/:id      # SSE — single KPI filtered by ID
```

Trigger installed automatically:
```sql
CREATE TRIGGER kpi_stream_trigger
AFTER INSERT OR UPDATE OR DELETE ON kpis
FOR EACH ROW EXECUTE FUNCTION notify_kpi_change();
```

### Phase 3 — Real-time Anomaly Monitoring

```
GET  /api/v1/stream/anomalies              # SSE — all orgs
GET  /api/v1/stream/anomalies/:org_id      # SSE — org-scoped
POST /api/v1/stream/anomalies/trigger      # on-demand Z-score scan
```

Trigger request body:
```json
{
  "org_id": "550e8400-...",
  "values": [12000, 11500, 45000, 11200],
  "threshold": 2.5
}
```

### Phase 4 — Streaming Aggregation Pipelines

Declarative, windowed aggregation over any event topic. Supports **tumbling** (non-overlapping) and **sliding** (overlapping) windows.

```
POST   /api/v1/stream/pipelines            # create pipeline
GET    /api/v1/stream/pipelines            # list active pipelines
GET    /api/v1/stream/pipelines/:id        # SSE — live window results
GET    /api/v1/stream/pipelines/:id/result # latest result (REST)
DELETE /api/v1/stream/pipelines/:id        # stop pipeline
```

Pipeline definition example:
```json
{
  "name": "Revenue per minute",
  "source_topic": "kpi",
  "field": "value",
  "aggregation": "sum",
  "window": {
    "type": "tumbling",
    "size_seconds": 60
  }
}
```

Supported aggregations: `sum` · `avg` · `count` · `min` · `max`

### Phase 5 — Distributed Analytics Processing

RabbitMQ routes heavy analytics tasks across multiple instances. The broker operates in **no-op mode** when `RABBITMQ_CLOUD_URL` is not set — the application starts cleanly in either case.

```
Exchange:  fastbi.analytics
Task queue: fastbi.analytics.tasks
Result queue: fastbi.analytics.results
```

Results received from any worker instance are forwarded to the local EventBus so all SSE clients receive them regardless of which node processed the work.

### Phase 6 — Live Operational Metrics

A Fiber middleware records every HTTP request into a 10 000-entry ring buffer. A background ticker publishes aggregated snapshots every 5 seconds.

```
GET /api/v1/stream/metrics           # SSE — live metric.tick events
GET /api/v1/stream/metrics/snapshot  # current snapshot (REST)
```

Snapshot fields: `requests_per_minute` · `error_rate` · `p50/p95/p99_latency_ms` · `status_codes` · `top_paths` · `active_connections`

### Phase 7 — Near Real-time Report Generation

Long-running reports emit incremental progress events. Clients subscribe to the SSE feed and receive updates as each stage completes.

```
POST /api/v1/stream/reports/generate     # start job → returns job_id
GET  /api/v1/stream/reports/:job_id      # SSE — progress + result
GET  /api/v1/stream/reports/:job_id/status  # poll status (REST)
```

Generate request:
```json
{
  "org_id": "550e8400-...",
  "report_type": "kpi_list",
  "params": { "organization_name": "acme-corp" }
}
```

Supported `report_type` values: `kpi_list` · `gross_margin`

Progress event sequence:
```
report.progress  { progress: 0,   message: "Job started" }
report.progress  { progress: 25,  message: "Fetching KPIs" }
report.progress  { progress: 60,  message: "Aggregating data" }
report.progress  { progress: 90,  message: "Finalising" }
report.completed { progress: 100, result: { ... } }
```

---

## AI Intelligence Engine

An autonomous analytics engine that detects anomalies, identifies root causes, and generates recommendations — built entirely in pure Go without LLM dependencies.

### Agent Execution Flow (ReAct Pattern)

```
User Request: "Diagnose why sales dropped 15%"
        │
        ▼
┌─────────────────────────────────────────────────────────┐
│  PLANNER — Decision Tree                                │
│  Goal: diagnose_decline                                 │
│  Steps: calculate_growth → analyze_by_dimension(×2)    │
│         → root_cause_analysis → find_similar_patterns  │
│         → generate_recommendations                      │
└──────────────────────────┬──────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│  REASONER — Scoring                                     │
│  diagnose_decline     → score 0.85 (high urgency)       │
│  find_opportunities   → score 0.40 (deprioritised)      │
│  ✓ Proceed with diagnose_decline                        │
└──────────────────────────┬──────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│  EXECUTOR — Tool Calls                                  │
│  Tool 1: calculate_growth  →  current 850k, prev 1M     │
│  Tool 2: analyze_by_dimension(category)                 │
│            Electronics −40%,  Clothing +17%             │
│  Tool 3: root_cause_analysis                            │
│            Electronics contribution: 133%               │
└──────────────────────────┬──────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│  RAG ENGINE — TF-IDF Semantic Search                    │
│  Query: "Electronics category sales drop"               │
│  Match: "Electronics inventory shortage March 2024"     │
│         similarity 0.87                                 │
└──────────────────────────┬──────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│  BEHAVIORAL MEMORY — Pattern Lookup                     │
│  Found: launch_category_promotion (85% effectiveness)   │
└──────────────────────────┬──────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│  RECOMMENDATION GENERATOR                               │
│  1. Focus on Electronics (133% of decline)              │
│  2. Launch category promotion (85% effective history)   │
│  3. Investigate inventory levels                        │
│  4. Monitor competitor pricing                          │
└─────────────────────────────────────────────────────────┘
```

### Anomaly Detection

Three statistical methods run in parallel:

| Method | Algorithm | Trigger |
|--------|-----------|---------|
| Z-Score | `\|value − mean\| / σ > threshold` | Default threshold: 2.5 |
| IQR | `value > Q3 + 1.5×IQR` | Outlier fence |
| Moving Average | Z-score vs 7-day window | Sudden spikes |

### Root Cause Analysis

```
Total Decline = 150,000
Electronics contribution = 200,000 / 150,000 = 133%  ← PRIMARY DRIVER
Physical channel        =  100,000 / 150,000 =  67%
Southeast region        =   80,000 / 150,000 =  53%
```

### MCP — Multi-Agent Coordinator

```
API Request → SubmitTask → taskQueue channel (capacity 100)
                               │
                    ┌──────────┴──────────┐
                    │   5 Worker goroutines │
                    └──────────┬──────────┘
                               │
                    agentEngine.Execute() → results map
                               │
                    GET /task/:id/result ← Client polling
```

---

## Custom Dashboards

FastBI supports fully customizable, **organization-scoped dashboards**. Each organization can build its own private dashboards — dashboards are never shared across organizations. A global library of **dashboard templates** lets any organization bootstrap from a pre-built model and then customize it freely.

### Architecture Overview

```
┌──────────────────────────────────────────────────────────────────┐
│                    Dashboard Feature                              │
│                                                                   │
│  ┌──────────────────────────┐    ┌───────────────────────────┐   │
│  │   Dashboard Templates    │    │   Organization Dashboards  │   │
│  │   (global, shared)       │    │   (private per org)        │   │
│  │                          │    │                            │   │
│  │  · name                  │───►│  · name                    │   │
│  │  · category              │    │  · organization_id (FK)    │   │
│  │  · layout (JSONB)        │    │  · template_id (optional)  │   │
│  │  · widgets (JSONB)       │    │  · layout (JSONB)          │   │
│  │  · tags                  │    │  · is_default              │   │
│  │  · is_active             │    │  · soft-delete             │   │
│  └──────────────────────────┘    └─────────────┬─────────────┘   │
│                                                 │                  │
│                                                 ▼                  │
│                                  ┌───────────────────────────┐   │
│                                  │      Dashboard Widgets     │   │
│                                  │                            │   │
│                                  │  · widget_type             │   │
│                                  │  · kpi_id (optional FK)    │   │
│                                  │  · config (JSONB)          │   │
│                                  │  · position + size (JSONB) │   │
│                                  │  · refresh_interval        │   │
│                                  └───────────────────────────┘   │
└──────────────────────────────────────────────────────────────────┘
```

### Key Design Decisions

| Rule | Detail |
|------|--------|
| **Org isolation** | Every dashboard read/write requires `organization_name`, which is resolved to `organization_id` before any query — same pattern as `KPIService` |
| **No cross-org sharing** | Dashboards belong exclusively to one organization; there is no sharing mechanism by design |
| **Template inheritance** | Creating a dashboard from a template auto-populates its widgets; after creation the dashboard is fully independent |
| **Single default** | A PostgreSQL unique partial index ensures only one `is_default = TRUE` dashboard can exist per organization at a time |
| **Soft delete** | Dashboards are soft-deleted via `deleted_at`; widgets are hard-deleted (cascade) when their dashboard is removed |

### Widget Types

| Value | Description |
|-------|-------------|
| `kpi_card` | Single KPI metric card |
| `bar_chart` | Vertical / horizontal bar chart |
| `line_chart` | Time-series line chart |
| `pie_chart` | Distribution pie / donut chart |
| `table` | Tabular data grid |
| `gauge` | Radial progress gauge |
| `heatmap` | Two-dimensional heat map |
| `text` | Free-text / markdown panel |

### Quick Start

**1. Create a global template:**
```json
POST /api/v1/dashboards/templates
{
  "name": "Sales Overview",
  "category": "sales",
  "tags": ["sales", "revenue"],
  "layout": { "columns": 12, "row_height": 50 },
  "widgets": [
    {
      "widget_type": "kpi_card",
      "title": "Total Revenue",
      "position": { "x": 0, "y": 0 },
      "size": { "w": 4, "h": 2 }
    },
    {
      "widget_type": "line_chart",
      "title": "Revenue Trend",
      "position": { "x": 4, "y": 0 },
      "size": { "w": 8, "h": 4 }
    }
  ]
}
```

**2. Create an organization dashboard from that template:**
```json
POST /api/v1/dashboards/
{
  "organization_name": "acme-corp",
  "template_id": "<template-uuid>",
  "name": "Acme Sales Dashboard",
  "is_default": true
}
```
→ The template's widget definitions are automatically copied into the new dashboard.

**3. Add a KPI-linked widget:**
```json
POST /api/v1/dashboards/<dashboard-id>/widgets
{
  "organization_name": "acme-corp",
  "widget_type": "gauge",
  "title": "Gross Margin",
  "kpi_id": "<kpi-uuid>",
  "config": { "min": 0, "max": 100, "unit": "%" },
  "position": { "x": 0, "y": 4 },
  "size": { "w": 3, "h": 3 },
  "refresh_interval": 60
}
```

**4. Retrieve the full dashboard (with widgets):**
```
GET /api/v1/dashboards/<dashboard-id>?organization_name=acme-corp
```

---

## Report Lifecycle & Review Workflow

A schedule-driven pipeline that takes a report from creation to delivery through six sequential stages:

```
Report Schedule (CRON) → Job Queue (priority/retry/DLQ) → Run State Machine
  → Knowledge Base (TF-IDF RAG) → AI Narrative Generation → Human Review Gate → FORMATTING → DELIVERED
```

### State Machine

```
SCHEDULED → QUEUED → GENERATING ──────────────────────────────────────────────►─┐
                          │                                                        │
                          ▼                                                        │
                   REVIEW_PENDING ─── approve ──► APPROVED ──► FORMATTING         │
                          │                                         │              │
                          └──── reject (+ comments) ──► GENERATING ┘              │
                                                                                   │
                    FORMATTING ──► EXPORTING ──► DISTRIBUTING ──► DELIVERED        │
                          │              │               │                          │
                          └──────────────┴───────────────┴──► FAILED               │
                                                                   │               │
                                                          RETRYING ──► QUEUED      │
                                                                   │               │
                                                          DEAD_LETTERED ◄──────────┘
```

Every state transition is persisted to `report_run_stages` with timing and metadata, producing a full audit timeline on each run.

**SSE events emitted per transition:** `report.run.<new_status>` published to both the global `report` topic and the run-scoped topic `report.run.<run_id>`.

---

### Schedule Engine (issue #53)

Organizations define when reports run via CRON expressions or named cadences. The engine computes `next_run_at` at write time and emits a `report.scheduled` event to the EventBus when a schedule fires. On-demand triggering is also available without waiting for the next CRON window.

```
POST   /api/v1/reports/schedules                   # create schedule
GET    /api/v1/reports/schedules                   # list schedules (?is_active=)
GET    /api/v1/reports/schedules/:id               # get schedule
PUT    /api/v1/reports/schedules/:id               # update schedule
DELETE /api/v1/reports/schedules/:id               # deactivate (soft-delete)
POST   /api/v1/reports/schedules/:id/trigger       # fire immediately
```

Create schedule request — supports both raw CRON and named cadences:
```json
{
  "organization_id": "<uuid>",
  "template_id": "<uuid>",
  "name": "Weekly Executive Report",
  "cadence": "weekly",
  "timezone": "America/Sao_Paulo",
  "export_format": "pdf",
  "language": "en",
  "distribution_list_id": "<uuid>"
}
```

**Named cadences → CRON mapping:**

| Cadence | Expression | Fires |
|---------|-----------|-------|
| `daily` | `0 0 * * *` | Every day at midnight |
| `weekly` | `0 0 * * 1` | Every Monday at midnight |
| `monthly` | `0 0 1 * *` | 1st of every month |
| `quarterly` | `0 0 1 1,4,7,10 *` | 1st of Jan/Apr/Jul/Oct |

Raw 5-field CRON expressions are also accepted when `cron_expression` is provided instead of `cadence`. The `next_run_at` field is calculated automatically in the organization's timezone and stored in UTC.

---

### Job Queue (issue #54)

When a schedule fires it enqueues a `ReportJob`. Jobs are routed through a **priority queue** backed by RabbitMQ exchange `fastbi.reports` with two lanes: `high` and `normal`. Five worker goroutines process jobs concurrently. Failed jobs are retried with **exponential backoff** up to `max_attempts` (default: 3), then moved to the dead-letter queue.

```
Exchange:   fastbi.reports
High queue: fastbi.reports.jobs.high    (routing key: report.job.high)
Norm queue: fastbi.reports.jobs.normal  (routing key: report.job.normal)
DLQ:        fastbi.reports.dlq          (routing key: report.job.dead_lettered)
```

```
GET  /api/v1/reports/jobs                     # list jobs (?status=)
GET  /api/v1/reports/jobs/metrics             # queue depth, DLQ size, failure rate
GET  /api/v1/reports/jobs/:id                 # get job detail
POST /api/v1/reports/jobs/:id/retry           # re-enqueue a dead-lettered job
```

Queue metrics response:
```json
{
  "queue_depth": 12,
  "processing_count": 3,
  "dlq_size": 1,
  "failure_rate": 0.04
}
```

**Retry policy:** base delay 30 s, multiplied exponentially per attempt, capped at 1 hour. Email notification is sent when a job reaches the DLQ.

**Job status values:** `queued` · `processing` · `completed` · `failed` · `retrying` · `dead_lettered`

---

### Phase 1 — Report Run Lifecycle (issue #55)

```
POST   /api/v1/reports/runs                           # create a run (SCHEDULED)
GET    /api/v1/reports/runs                           # list runs (?status=)
GET    /api/v1/reports/runs/:stage_started_at         # filter by stage start timestamp
POST   /api/v1/reports/runs/:created_at/transition    # advance to any valid next state
POST   /api/v1/reports/runs/:created_at/approve       # shortcut: REVIEW_PENDING → APPROVED
GET    /api/v1/stream/reports/runs/:created_at        # SSE — live state changes for a run
```

Create run request:
```json
{
  "organization_name": "acme-corp",
  "schedule_name": "weekly-executive",
  "metadata": { "triggered_by": "cron" }
}
```

Transition request:
```json
{
  "to_status": "queued",
  "metadata": { "queue_position": 3 }
}
```

Run response includes a `stage_timeline` array with entry/exit timestamps and duration per stage.

---

### Phase 2 — Report Knowledge Base / RAG (issue #56)

A TF-IDF retrieval engine indexes KPI values, sales records, gross-margin data, and financial transactions. The narrative engine queries this index rather than raw tables, giving it pre-scored, ranked context passages with source references.

```
GET  /api/v1/reports/knowledge-base                          # retrieve context
     ?organization_name=acme-corp&report_type=executive&top_k=5
POST /api/v1/reports/knowledge-base/reindex                  # force full re-index
GET  /api/v1/reports/knowledge-base/sources                  # list indexed source types
```

Context document (returned by GET):
```json
{
  "source": "kpi_values",
  "source_ref": "kpi:gross-margin:2026-Q1",
  "content": "Gross margin for Q1 2026 was 38.4%...",
  "score": 0.91
}
```

---

### Phase 3 — AI Narrative Generation (issue #57)

Generates human-readable report sections grounded exclusively in the indexed knowledge base. Each claim carries a source reference and a confidence score. A **±5% data-integrity guard** flags or rejects any claim whose stated value deviates more than 5% from the source record — preventing hallucinated numbers from reaching the reviewer.

```
POST /api/v1/reports/narratives/generate    # generate narrative sections for a run
GET  /api/v1/reports/narratives/:run_id     # retrieve sections for an existing run
```

Generate request:
```json
{
  "run_id": "<uuid>",
  "organization_name": "acme-corp",
  "top_k": 5,
  "lookback_days": 90,
  "sections": [
    { "section_id": "exec_summary", "title": "Executive Summary", "section_type": "executive" },
    { "section_id": "revenue",      "title": "Revenue Analysis",  "section_type": "revenue"   }
  ]
}
```

Narrative section response:
```json
{
  "section_id": "revenue",
  "section_title": "Revenue Analysis",
  "text": "Revenue for Q1 2026 reached $4.2M, up 12% year-over-year...",
  "citations": [
    {
      "text": "Revenue for Q1 2026 reached $4.2M",
      "source_ref": "sales:2026-Q1:total",
      "value": 4200000,
      "verified": true,
      "confidence": 0.95
    }
  ],
  "data_integrity_score": 0.97,
  "is_flagged": false
}
```

`is_flagged = true` means at least one claim failed the ±5% guard — the reviewer must inspect before the run can advance to FORMATTING.

---

### Phase 4 — Human-in-the-Loop Review & Override (issue #58)

After narrative generation completes the run enters `REVIEW_PENDING`. A human reviewer can **approve**, **reject with comments**, or **override individual sections** without discarding the whole run.

```
GET  /api/v1/reports/runs/:run_id/review                          # inspect run + sections + overrides
POST /api/v1/reports/runs/:run_id/review/approve                  # approve → advances to FORMATTING
POST /api/v1/reports/runs/:run_id/review/reject                   # reject → returns to GENERATING
PUT  /api/v1/reports/runs/:run_id/sections/:section_id/override   # replace one AI section
```

**Approve** — advances the run `REVIEW_PENDING → APPROVED → FORMATTING`:
```json
POST /api/v1/reports/runs/<run_id>/review/approve
{
  "reviewer_id": "<user-uuid>",
  "comments": "Looks good, approved for distribution."
}
```

**Reject** — returns the run to `GENERATING` and injects the reviewer's comments as generation hints for the next pass:
```json
POST /api/v1/reports/runs/<run_id>/review/reject
{
  "reviewer_id": "<user-uuid>",
  "comments": "Revenue figure in section 2 seems off — please re-check Q1 data."
}
```

**Override a single section** — replaces only the specified section; the original AI text is preserved immutably in `report_section_overrides`:
```json
PUT /api/v1/reports/runs/<run_id>/sections/exec_summary/override
{
  "override_by": "<user-uuid>",
  "override_text": "Q1 revenue exceeded forecast by 8%...",
  "override_reason": "Corrected for late accounting adjustment"
}
```

**GET review details** returns the current run state, all narrative sections with citations and integrity scores, the latest review record (if any), and all section overrides applied:
```json
{
  "run_id": "<uuid>",
  "run_status": "review_pending",
  "sections": [ { "section_id": "...", "is_flagged": false, "citations": [ ... ] } ],
  "review": { "status": "pending", "reviewer_id": null },
  "overrides": []
}
```

**Review status values:** `pending` · `approved` · `rejected` · `overridden`

**SSE events:** `report.run.review_approved` and `report.run.review_rejected` are emitted to both the global `report` topic and the run-scoped `report.run.<run_id>` topic so live dashboards update in real time.

---

### Report Execution Analytics

Aggregated metrics over the run population, available to the AI Intelligence Engine:

```
GET /api/v1/ai/report-runs/status-distribution   # % of runs per status
GET /api/v1/ai/report-runs/stage-bottlenecks      # avg time spent per stage
GET /api/v1/ai/report-runs/failure-rate           # failure % over time
GET /api/v1/ai/report-runs/delivery-trend         # delivery time trend
```

---

## Report Template System

The **Template Designer** (issue #62, part of task #49) lets organizations compose structured report templates from typed sections and configurable widgets — without exposing any internal UUIDs. Templates are organized by named path parameters; organization scoping is always done via the `organization_name` query parameter.

### Conceptual Model

```
report_templates (name, organization_id)
  ├── report_template_sections (order_index, type, config, visibility_rule)
  │     └── report_template_widgets (widget_order, widget_type, data_binding, style_config)
  ├── report_template_catalog  (scope, industry_tag, preview_url, usage_count, current_version)
  └── report_template_versions (version, sections_snapshot JSONB, organization_id)
```

Every layer is isolated by `organization_id` and addressed by human-readable names or integer positions — never by raw UUIDs.

### Section Types

| `type` | Purpose | Required `config` fields |
|--------|---------|--------------------------|
| `narrative` | AI-authored prose block | `prompt_fragment` |
| `kpi_summary` | KPI scorecard row | `kpi_codes` (array) |
| `chart` | Embedded chart | `chart_type`, `data_source` |
| `table` | Tabular data grid | `columns` (array), `data_source` |
| `executive_summary` | Top-level summary block | `max_words` |
| `custom_html` | Free HTML/markdown | `html_content` |

### Visibility Rule Evaluator

Each section carries an optional `visibility_rule` JSONB column evaluated at render time against a runtime context map. An absent or empty rule always includes the section.

**Simple condition:**
```json
{ "field": "revenue", "operator": "gt", "value": 1000000 }
```

**Compound `and` / `or` (recursive):**
```json
{
  "or": [
    {
      "and": [
        { "field": "revenue", "operator": "gt", "value": 1000000 },
        { "field": "region",  "operator": "eq", "value": "LATAM"  }
      ]
    },
    { "field": "is_vip", "operator": "eq", "value": true }
  ]
}
```

**Supported operators:** `eq` · `ne` · `gt` · `gte` · `lt` · `lte` · `contains` · `in`

### KPI Binding Validation

Widget `data_binding` JSONB accepts single or multi-KPI references. Both forms are validated against `public.kpis` before the widget is persisted:

```json
{ "kpi_code": "gross_margin" }
{ "kpi_codes": ["revenue_total", "gross_margin", "churn_rate"] }
```

Any unrecognized `kpi_code` returns `422 Unprocessable Entity` with the offending codes listed.

### Narrative Fragments Integration

```
GET /api/v1/report-templates/:name/sections/narrative-fragments?organization_name=acme-corp
```

Returns all `narrative`-type sections mapped to the `NarrativeSectionRequest` shape consumed by the AI authoring pipeline. A single call seeds the generation engine with all prompt fragments for a given template.

Response:
```json
[
  {
    "section_id":      "uuid",
    "title":           "Executive Summary",
    "section_type":    "narrative",
    "prompt_fragment": "Summarise Q1 financial performance in 3 paragraphs…"
  }
]
```

### Section & Widget API

All endpoints require `organization_name` as a **query parameter**. Sections are addressed by `order_index` (integer); widgets by `widget_order` (integer). No UUIDs appear in any route or request body.

**Sections:**
```
POST   /api/v1/report-templates/:name/sections                                           # create section
GET    /api/v1/report-templates/:name/sections                                           # list sections
GET    /api/v1/report-templates/:name/sections/:order_index                              # get section
PUT    /api/v1/report-templates/:name/sections/:order_index                              # update section
DELETE /api/v1/report-templates/:name/sections/:order_index                              # delete section
PATCH  /api/v1/report-templates/:name/sections/reorder                                   # atomic reorder
GET    /api/v1/report-templates/:name/sections/narrative-fragments                       # narrative feed
```

**Widgets:**
```
POST   /api/v1/report-templates/:name/sections/:order_index/widgets                      # add widget
GET    /api/v1/report-templates/:name/sections/:order_index/widgets                      # list widgets
PUT    /api/v1/report-templates/:name/sections/:order_index/widgets/:widget_order        # update widget
DELETE /api/v1/report-templates/:name/sections/:order_index/widgets/:widget_order        # remove widget
PATCH  /api/v1/report-templates/:name/sections/:order_index/widgets/reorder              # atomic reorder
```

**Create section example:**
```json
POST /api/v1/report-templates/q1-executive/sections?organization_name=acme-corp
{
  "title":       "Revenue Overview",
  "type":        "kpi_summary",
  "order_index": 1,
  "config":      { "kpi_codes": ["revenue_total", "gross_margin"] },
  "is_optional": false,
  "visibility_rule": { "field": "revenue", "operator": "gt", "value": 0 }
}
```

**Atomic reorder example:**
```json
PATCH /api/v1/report-templates/q1-executive/sections/reorder?organization_name=acme-corp
{
  "order": [3, 1, 2]
}
```

The reorder operation uses a **negative-staging technique** — all indices are first set to `-(index+1)`, then remapped — to avoid UNIQUE constraint conflicts during the batch update.

---

## Template Library, Versioning & Cloning

The **Template Library** (issue #63, part of task #49) extends the Template Designer with immutable version history, one-command rollback, independent cloning, and a two-tier scope system that separates platform-managed templates from organization-private ones.

### Versioning

Every `PUT /api/v1/reports/templates/:name` automatically snapshots the current section + widget tree into an immutable row in `report_template_versions` **before** applying the update. No version row is ever deleted.

```
PUT /:name  ──► snapshot current state → increment current_version → apply changes
                        │
                        └─► report_template_versions
                              { organization_id, template_id, version, sections_snapshot JSONB }
```

The snapshot format stores the full section + widget tree:
```json
{
  "sections": [
    {
      "type": "chart",
      "order_index": 0,
      "config": { "chart_type": "bar", "metric_query": "SELECT 1" },
      "is_optional": false,
      "widgets": [
        { "widget_type": "kpi_card", "order_index": 0, "data_binding": {}, "style_config": {} }
      ]
    }
  ]
}
```

### Rollback

Rolling back to a prior version is itself a versioned operation — the current state is snapshotted first, then the target version is restored. The version counter always increments; history is never rewritten.

```
POST /:name/rollback/:version
  1. Snapshot current state → version N
  2. Restore sections + widgets from target snapshot
  3. Bump current_version to N+1
```

Attempting to roll back to the current version or a future version returns `400 Bad Request`.

### Cloning

A clone produces a **fully independent** copy of a template. Sections and widgets are deep-copied under a new template ID. The clone's `source_template_id` and `source_version` fields in the catalog record its origin for traceability; after creation the two templates share no data.

```json
POST /api/v1/reports/templates/q1-executive/clone?organization_name=acme-corp
{
  "organization_name": "acme-corp",
  "new_name":          "q1-executive-v2",
  "description":       "Customised version for LATAM market",
  "scope":             "organization",
  "created_by":        "carol@acme.com"
}
```

### Library Scoping

| Scope | Who manages | Tenant access | Typical use |
|-------|-------------|---------------|-------------|
| `platform` | Any organization | Discoverable by all organizations; only the owning org can modify | Canonical industry templates shared across tenants |
| `organization` | Tenant | Full read/write (org-private) | Private org-specific templates |

Every template—regardless of scope—is owned by an organization via `organization_id NOT NULL`. `scope=platform` is a visibility flag: it makes the template discoverable by all tenants. Only the owning organization can update or rollback a platform template. Other tenants must **clone it first** to customize.

### Catalog Metadata

Each template has exactly one row in `report_template_catalog`. This table extends `report_templates` without touching its schema, so all existing INSERT queries remain unaffected.

| Field | Type | Description |
|-------|------|-------------|
| `scope` | `varchar(20)` | `platform` or `organization` |
| `industry_tag` | `varchar(100)` | Optional domain label (e.g. `retail`, `fintech`) |
| `preview_url` | `text` | Optional thumbnail / preview image URL |
| `usage_count` | `integer` | Incremented each time the template is used to generate a report |
| `current_version` | `integer` | Tracks the latest version number |
| `source_template_id` | `uuid` | Set on cloned templates; references the origin template |
| `source_version` | `integer` | Version of the origin template at clone time |

### Usage Count Tracking

`usage_count` in `report_template_catalog` reflects how many report runs have used each template. The increment is driven by the Report Run state machine when a run reaches the `delivered` status.

**How it works:**

1. When calling `POST /api/v1/reports/runs/:id/transition` (or `TransitionByCreatedAt`) with `to_status: "delivered"`, include `template_id` in the metadata body:

```json
{
  "to_status": "delivered",
  "metadata": {
    "template_id": "550e8400-e29b-41d4-a716-446655440000"
  }
}
```

2. `ReportRunStateMachineService.Transition` detects the `Delivered` status and calls `TemplateLibraryService.IncrementUsageCount(templateID)` automatically.
3. The increment is **best-effort** — failure is logged but does not abort the transition.
4. If `template_id` is absent from metadata (e.g., the run was not template-driven), the tracker is skipped silently.

**Wiring in `initializers/services.go`:**

```go
reportRunService.WithUsageTracker(templateLibraryService)
```

The `TemplateUsageTracker` interface (defined in `services/contracts/reporting/report_run_contract.go`) decouples the two services — no import cycle.

### DoS Guards

| Guard | Limit |
|-------|-------|
| Sections per snapshot | 100 (`maxSnapshotSections`) |
| Widgets across all sections per snapshot | 200 (`maxSnapshotWidgets`) |

These limits are enforced both on rollback restore and on clone. Snapshots that exceed either limit are rejected with `400 Bad Request`.

### Endpoints

All endpoints require `organization_name` as a query parameter. Templates are addressed by `:name` (string); versions by `:version` (integer).

```
GET    /api/v1/reports/templates                          # list templates (?organization_name=&scope=platform|organization|all)
POST   /api/v1/reports/templates                          # create template
GET    /api/v1/reports/templates/:name                    # get template (?organization_name=)
PUT    /api/v1/reports/templates/:name                    # update → auto-creates version snapshot
POST   /api/v1/reports/templates/:name/clone              # clone into a new independent template
GET    /api/v1/reports/templates/:name/versions           # list full version history (?organization_name=)
GET    /api/v1/reports/templates/:name/versions/:version  # get a specific version snapshot
POST   /api/v1/reports/templates/:name/rollback/:version  # rollback (versioned — bumps version counter)
```

**Create template request:**
```json
POST /api/v1/reports/templates?organization_name=acme-corp
{
  "name":          "q1-executive",
  "description":   "Q1 Executive Report",
  "category":      "financial",
  "industry_tag":  "retail",
  "export_format": "pdf",
  "language":      "en",
  "scope":         "organization",
  "created_by":    "alice@acme.com"
}
```

**Update template (auto-versioned):**
```json
PUT /api/v1/reports/templates/q1-executive?organization_name=acme-corp
{
  "description":   "Q1 Executive Report — revised",
  "category":      "financial",
  "industry_tag":  "retail",
  "changed_by":    "bob@acme.com",
  "change_summary": "Added revenue section"
}
```

**List version history:**
```
GET /api/v1/reports/templates/q1-executive/versions?organization_name=acme-corp
```
```json
[
  {
    "id": "dddddddd-...",
    "organization_id": "aaaaaaaa-...",
    "template_id": "bbbbbbbb-...",
    "version": 1,
    "sections_snapshot": { "sections": [ ... ] },
    "changed_by": "alice@acme.com",
    "change_summary": "initial",
    "created_at": "2026-06-25T12:00:00Z"
  }
]
```

**Rollback:**
```json
POST /api/v1/reports/templates/q1-executive/rollback/1?organization_name=acme-corp
{
  "organization_name": "acme-corp",
  "changed_by":        "bob@acme.com"
}
```

---

## Export & Rendering

### Excel Export — Pivot-Ready Tables & Embedded Charts (issue #60)

Generates `.xlsx` workbooks from report data with pre-configured pivot tables and embedded chart objects. Compatible with Excel 2016+ and LibreOffice Calc.

```
POST /api/v1/reports/export/excel?organization_name=acme-corp
{
  "template_name": "q1-executive",
  "include_pivot":  true,
  "include_charts": true,
  "sheet_names":    ["Revenue", "Gross Margin"]
}
```

Response: `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` binary with `Content-Disposition: attachment; filename="report.xlsx"`.

### CSV Export — Configurable Field Mapping & Data Sanitization (issue #61)

Exports tabular report sections to CSV with per-organization field-mapping profiles stored as JSONB. Column order, header labels, and output encoding are fully configurable per profile.

```
POST   /api/v1/reports/export/csv?organization_name=acme-corp    # export with active profile
GET    /api/v1/reports/export/csv/profiles                        # list org mapping profiles
POST   /api/v1/reports/export/csv/profiles                        # create/update profile
DELETE /api/v1/reports/export/csv/profiles/:name                  # remove profile
```

Export request:
```json
{
  "template_name": "q1-executive",
  "profile_name":  "finance-team",
  "encoding":      "utf-8",
  "delimiter":     ","
}
```

**Field mapping profile:**
```json
{
  "profile_name": "finance-team",
  "field_map": {
    "revenue_total": "Total Revenue",
    "gross_margin":  "Gross Margin %",
    "churn_rate":    "Churn Rate"
  },
  "column_order": ["revenue_total", "gross_margin", "churn_rate"],
  "encoding":     "utf-8"
}
```

**Supported encodings:** `utf-8` · `utf-16` · `iso-8859-1`

**Data sanitization:** All cell values are stripped of CSV-injection prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`) before writing.

---

## Client Database Connections

FastBI can proxy queries against external databases registered by each organization. Connections are stored with AES-encrypted credentials and pooled internally — callers always reference them by name, never by raw ID.

### Supported databases

| `db_type` value | Driver |
|-----------------|--------|
| `postgres` | `lib/pq` |
| `mysql` | `go-sql-driver/mysql` |
| `sqlserver` | `denisenkom/go-mssqldb` |
| `oracle` | `sijms/go-ora` |

### Architecture

```
Client → POST /connections/:name/query
            │
            ▼
  QueryExecutorService
  ├── LRU result cache (TTL-based)
  ├── RowCountEstimator (EXPLAIN / sys.partitions)
  └── ConnectionPool (per connection_id, lazy-initialized)
            │
            ▼
  External DB (PostgreSQL / MySQL / SQL Server / Oracle)
```

### Connection management

```
POST   /api/v1/connections                                    # register connection (credentials encrypted at rest)
GET    /api/v1/connections                                    # list org connections (?organization_name=)
DELETE /api/v1/connections/:connection_name                   # remove connection + pool
POST   /api/v1/connections/:connection_name/test             # validate connectivity
GET    /api/v1/connections/stats                              # org-level connection statistics
```

Register request:
```json
{
  "organization_name": "acme-corp",
  "connection_name": "prod-dw",
  "db_type": "postgres",
  "host": "dw.internal",
  "port": 5432,
  "database_name": "analytics",
  "username": "reader",
  "password": "s3cr3t"
}
```

### Query execution

```
POST /api/v1/connections/:connection_name/query              # execute SQL query
POST /api/v1/connections/:connection_name/query/validate     # validate SQL without executing
POST /api/v1/connections/:connection_name/query/estimate     # estimate result row count
POST /api/v1/connections/query/batch                         # execute multiple queries in parallel
GET  /api/v1/connections/:connection_name/tables             # list tables (?schema=)
GET  /api/v1/connections/:connection_name/tables/:table/schema  # get column definitions
```

Query request:
```json
{
  "organization_name": "acme-corp",
  "query": "SELECT region, SUM(amount) FROM sales WHERE date >= $1 GROUP BY region",
  "params": ["2026-01-01"]
}
```

### Saved queries

Frequently used queries can be saved per connection and replayed by name.

```
POST   /api/v1/connections/saved-queries                     # save a query
GET    /api/v1/connections/saved-queries                     # list (?organization_name=&connection_id=&category=)
PUT    /api/v1/connections/saved-queries/:query_id           # update saved query
DELETE /api/v1/connections/saved-queries/:query_id           # delete saved query
```

### Query result cache

```
GET    /api/v1/connections/cache/stats    # cache hit rate, size, TTL info
DELETE /api/v1/connections/cache          # flush entire cache
```

Cache keys are derived from `(organization_id, connection_id, normalized_query, params)`. Results are evicted on TTL expiry or when the cache is manually flushed.

---

## API Reference

### Authentication

All protected routes require a Bearer token.

```
POST /api/v1/auth/token      # generate JWT
POST /api/v1/auth/validate   # validate JWT
```

### Custom Dashboards

**Templates** (global, available to all organizations):
```
POST   /api/v1/dashboards/templates            # create template
GET    /api/v1/dashboards/templates            # list templates (?category=&tag=&is_active=)
GET    /api/v1/dashboards/templates/:id        # get template
PUT    /api/v1/dashboards/templates/:id        # update template
DELETE /api/v1/dashboards/templates/:id        # deactivate template
```

**Dashboards** (private, organization-scoped):
```
POST   /api/v1/dashboards/                     # create dashboard (?organization_name=)
GET    /api/v1/dashboards/                     # list dashboards  (?organization_name=)
GET    /api/v1/dashboards/:id                  # get dashboard + widgets
PUT    /api/v1/dashboards/:id                  # update dashboard
DELETE /api/v1/dashboards/:id                  # soft delete
```

**Widgets**:
```
POST   /api/v1/dashboards/:dashboard_id/widgets                       # add widget
GET    /api/v1/dashboards/:dashboard_id/widgets                       # list widgets
PUT    /api/v1/dashboards/:dashboard_id/widgets/:widget_id            # update widget
DELETE /api/v1/dashboards/:dashboard_id/widgets/:widget_id            # remove widget
```

### KPIs

```
POST   /api/v1/kpis                    # create KPI
GET    /api/v1/kpis                    # list KPIs (filterable)
GET    /api/v1/kpis/:id                # get KPI
PUT    /api/v1/kpis/:id                # update KPI
DELETE /api/v1/kpis/:id                # soft delete
GET    /api/v1/kpis/:id/history        # version history
```

### Analytics

```
GET  /api/v1/analytics/revenue-insights
GET  /api/v1/analytics/expansion-opportunities
POST /api/v1/analytics/product-mix
POST /api/v1/analytics/forecast
```

### Reports

**Revenue & Gross Margin:**
```
GET  /api/v1/reports/revenue/executive
GET  /api/v1/reports/revenue/regional/:region
GET  /api/v1/reports/revenue/business-unit/:business_unit
POST /api/v1/reports/revenue/calculate
GET  /api/v1/reports/revenue/time-series

GET  /api/v1/reports/gross-margin
GET  /api/v1/reports/gross-margin/by-product
GET  /api/v1/reports/gross-margin/by-customer-tier
GET  /api/v1/reports/gross-margin/by-region
GET  /api/v1/reports/gross-margin/by-channel
GET  /api/v1/reports/gross-margin/forecast
```

**Schedules (CRON engine):**
```
POST   /api/v1/reports/schedules                                      # create schedule
GET    /api/v1/reports/schedules                                      # list schedules (?is_active=)
GET    /api/v1/reports/schedules/:id                                  # get schedule
PUT    /api/v1/reports/schedules/:id                                  # update schedule
DELETE /api/v1/reports/schedules/:id                                  # deactivate
POST   /api/v1/reports/schedules/:id/trigger                          # on-demand trigger
```

**Job Queue:**
```
GET    /api/v1/reports/jobs                                           # list jobs (?status=)
GET    /api/v1/reports/jobs/metrics                                   # queue depth + failure rate
GET    /api/v1/reports/jobs/:id                                       # get job detail
POST   /api/v1/reports/jobs/:id/retry                                 # re-enqueue dead-lettered job
```

**Report Runs (lifecycle state machine):**
```
POST   /api/v1/reports/runs                                           # create run
GET    /api/v1/reports/runs                                           # list runs (?status=)
GET    /api/v1/reports/runs/:stage_started_at                         # filter by stage start
POST   /api/v1/reports/runs/:created_at/transition                    # advance state
POST   /api/v1/reports/runs/:created_at/approve                       # shortcut approve
```

**Human-in-the-Loop Review:**
```
GET    /api/v1/reports/runs/:run_id/review                            # inspect sections + review record
POST   /api/v1/reports/runs/:run_id/review/approve                    # approve → FORMATTING
POST   /api/v1/reports/runs/:run_id/review/reject                     # reject → GENERATING
PUT    /api/v1/reports/runs/:run_id/sections/:section_id/override     # replace AI section
```

**Knowledge Base (RAG):**
```
GET    /api/v1/reports/knowledge-base                                 # retrieve context (?organization_name=&report_type=&top_k=)
POST   /api/v1/reports/knowledge-base/reindex                         # force re-index
GET    /api/v1/reports/knowledge-base/sources                         # list indexed sources
```

**AI Narrative Generation:**
```
POST   /api/v1/reports/narratives/generate                            # generate narrative sections
GET    /api/v1/reports/narratives/:run_id                             # retrieve sections for a run
```

**Report Execution Analytics:**
```
GET    /api/v1/ai/report-runs/status-distribution
GET    /api/v1/ai/report-runs/stage-bottlenecks
GET    /api/v1/ai/report-runs/failure-rate
GET    /api/v1/ai/report-runs/delivery-trend
```

**Export & Rendering:**
```
POST   /api/v1/reports/export/excel                                       # Excel workbook (.xlsx)
POST   /api/v1/reports/export/csv                                         # CSV export with profile
GET    /api/v1/reports/export/csv/profiles                                # list CSV mapping profiles
POST   /api/v1/reports/export/csv/profiles                                # create/update profile
DELETE /api/v1/reports/export/csv/profiles/:name                          # remove profile
```

### Report Template Designer (issue #62)

**Sections** (`organization_name` required as query param; sections addressed by `order_index`):
```
POST   /api/v1/report-templates/:name/sections                            # create section
GET    /api/v1/report-templates/:name/sections                            # list sections
GET    /api/v1/report-templates/:name/sections/:order_index               # get section
PUT    /api/v1/report-templates/:name/sections/:order_index               # update section
DELETE /api/v1/report-templates/:name/sections/:order_index               # delete section
PATCH  /api/v1/report-templates/:name/sections/reorder                    # atomic reorder
GET    /api/v1/report-templates/:name/sections/narrative-fragments        # AI authoring feed
```

**Widgets** (widgets addressed by `widget_order`):
```
POST   /api/v1/report-templates/:name/sections/:order_index/widgets                   # add widget
GET    /api/v1/report-templates/:name/sections/:order_index/widgets                   # list widgets
PUT    /api/v1/report-templates/:name/sections/:order_index/widgets/:widget_order     # update widget
DELETE /api/v1/report-templates/:name/sections/:order_index/widgets/:widget_order     # remove widget
PATCH  /api/v1/report-templates/:name/sections/:order_index/widgets/reorder           # atomic reorder
```

### Template Library, Versioning & Cloning (issue #63)

All endpoints require `organization_name` as a query parameter. Templates are addressed by `:name`; versions by `:version` (integer).

```
GET    /api/v1/reports/templates                          # list templates (?scope=platform|organization|all)
POST   /api/v1/reports/templates                          # create template
GET    /api/v1/reports/templates/:name                    # get template
PUT    /api/v1/reports/templates/:name                    # update → auto-creates immutable version snapshot
POST   /api/v1/reports/templates/:name/clone              # clone into a fully independent template
GET    /api/v1/reports/templates/:name/versions           # list version history (ordered ASC)
GET    /api/v1/reports/templates/:name/versions/:version  # get a specific version snapshot
POST   /api/v1/reports/templates/:name/rollback/:version  # rollback (versioned — bumps version counter)
```

### Sales Analyzer (NLP + AI)

```
POST /api/v1/sales/ask        # natural language query
POST /api/v1/sales/context    # semantic context retrieval
GET  /api/v1/sales/tables     # table discovery
POST /api/v1/sales/predict    # trend prediction
GET  /api/v1/sales/insights   # generate insights
GET  /api/v1/sales/health
```

### Client Database Connections

```
POST   /api/v1/connections                                            # register connection
GET    /api/v1/connections                                            # list connections (?organization_name=)
DELETE /api/v1/connections/:connection_name                           # remove connection
POST   /api/v1/connections/:connection_name/test                      # test connectivity
GET    /api/v1/connections/stats                                      # connection statistics
GET    /api/v1/connections/cache/stats                                # query cache stats
DELETE /api/v1/connections/cache                                      # flush query cache
POST   /api/v1/connections/query/batch                                # parallel batch queries
POST   /api/v1/connections/saved-queries                              # save query
GET    /api/v1/connections/saved-queries                              # list saved queries
PUT    /api/v1/connections/saved-queries/:query_id                    # update saved query
DELETE /api/v1/connections/saved-queries/:query_id                    # delete saved query
POST   /api/v1/connections/:connection_name/query                     # execute query
POST   /api/v1/connections/:connection_name/query/validate            # validate SQL
POST   /api/v1/connections/:connection_name/query/estimate            # estimate row count
GET    /api/v1/connections/:connection_name/tables                    # list tables
GET    /api/v1/connections/:connection_name/tables/:table/schema      # get table schema
```

### Machine Learning

```
POST /api/v1/ml/linear-regression/train
POST /api/v1/ml/linear-regression/predict
POST /api/v1/ml/linear-regression/batch-predict
GET  /api/v1/ml/linear-regression/health
GET  /api/v1/ml/linear-regression/info
```

### Accounting Workflows

```
POST /api/v1/accounting/templates
GET  /api/v1/accounting/templates
GET  /api/v1/accounting/templates/category/:category
GET  /api/v1/accounting/templates/tax-regime/:tax_regime
PUT  /api/v1/accounting/templates/:id
POST /api/v1/accounting/workflows
GET  /api/v1/accounting/workflows/:fiscal_year
GET  /api/v1/accounting/compliance-calendar/:fiscal_year
```



### CSV Import

Upload a CSV file from the frontend and persist it as an import job scoped to an organization. The endpoint accepts standard `multipart/form-data` — no human intervention is required; the frontend builds the request programmatically and the API processes it end-to-end autonomously (M2M).

```
POST   /api/v1/imports/csv                        # upload and parse a CSV file
GET    /api/v1/imports/csv                        # list import jobs for an organization
GET    /api/v1/imports/csv/:import_job_name       # get a single import job by name
```

**Query parameters (all endpoints):**
| Parameter | Required | Description |
|---|---|---|
| `organization_name` | yes | Scopes the job to an organization (no raw UUIDs) |
| `import_job_name` | yes (POST / GET by name) | Human-readable key; re-uploading with the same name replaces the previous entry |

**POST body:** `multipart/form-data` with a single `file` field containing the CSV bytes.

**Success response — `201 Created`:**
```json
{
  "import_job_name": "sales-june",
  "filename": "sales_june_2026.csv",
  "total_rows": 1842,
  "headers": ["date", "product", "amount", "region"],
  "rows": [{ "date": "2026-06-01", "product": "A", "amount": "1200", "region": "BR" }, "..."],
  "raw_json": "[{...}]"
}
```

**Frontend example (JavaScript):**
```js
const form = new FormData();
form.append("file", csvFile); // File object from <input type="file">

const res = await fetch(
  "/api/v1/imports/csv?organization_name=Acme&import_job_name=sales-june",
  {
    method: "POST",
    headers: { Authorization: `Bearer ${token}` },
    body: form,
  }
);
const result = await res.json(); // CSVImportResult
```

**Concurrency model:**

The service enforces a semaphore of **20 concurrent imports**. CSV parsing is CPU-bound; the semaphore prevents resource exhaustion under burst traffic while keeping the endpoint fully autonomous. Requests beyond the 20-slot cap queue inside the semaphore and are released as slots free up. If the client context is cancelled (timeout or abort) while waiting, the request fails immediately with a descriptive error instead of hanging.

```
┌─────────────┐     multipart/form-data      ┌──────────────────────┐
│  Frontend   │ ─────────────────────────▶   │  POST /imports/csv   │
│  (browser)  │                              │  Fiber goroutine     │
└─────────────┘                              └──────────┬───────────┘
                                                        │ acquire sem (cap 20)
                                             ┌──────────▼───────────┐
                                             │  CSVImportService    │
                                             │  · parse CSV         │
                                             │  · upsert import_job │
                                             │  · release sem       │
                                             └──────────┬───────────┘
                                                        │ 201 + JSON
                                             ┌──────────▼───────────┐
                                             │  Frontend receives    │
                                             │  CSVImportResult      │
                                             └──────────────────────┘
```

### Real-time Streaming

```
# Global
GET  /api/v1/stream/events?topics=kpi,anomaly
GET  /api/v1/stream/health

# KPI Live Dashboards
GET  /api/v1/stream/kpis
GET  /api/v1/stream/kpis/:id

# Anomaly Monitoring
GET  /api/v1/stream/anomalies
GET  /api/v1/stream/anomalies/:org_id
POST /api/v1/stream/anomalies/trigger

# Aggregation Pipelines
POST   /api/v1/stream/pipelines
GET    /api/v1/stream/pipelines
GET    /api/v1/stream/pipelines/:id
GET    /api/v1/stream/pipelines/:id/result
DELETE /api/v1/stream/pipelines/:id

# Operational Metrics
GET /api/v1/stream/metrics
GET /api/v1/stream/metrics/snapshot

# Report Generation (streaming job)
POST /api/v1/stream/reports/generate
GET  /api/v1/stream/reports/:job_id
GET  /api/v1/stream/reports/:job_id/status

# Report Run State (lifecycle SSE)
GET  /api/v1/stream/reports/runs/:created_at
```

---

## Billing (Stripe Subscriptions)

Recurring billing via Stripe Subscriptions. The Go API owns subscription creation, persistence and renewal tracking. The Next.js app (fastbi-app) only creates the Stripe Customer, attaches the saved PaymentMethod and charges the first period via a one-off PaymentIntent at signup — the Go API never modifies the Next.js app.

### Endpoints

All endpoints are JWT protected.

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/v1/billing/reconcile` | Trigger reconciliation: converts paid PaymentIntents into Stripe Subscriptions |
| `POST` | `/api/v1/billing/plans/ensure` | Ensure Stripe prices exist for all catalog plans (idempotent) |
| `GET` | `/api/v1/billing/plans` | List the persisted plan catalog |
| `GET` | `/api/v1/billing/subscriptions?organization_id=` | Lookup a subscription by organization id |
| `POST` | `/api/v1/billing/subscriptions/cancel?organization_name=` | Cancel a subscription at period end, identified by the organization name (never the internal PK) |
| `POST` | `/api/v1/billing/subscriptions/:id/cancel` | Deprecated: cancel a subscription by its internal UUID |

### Plans

| Plan | Monthly (USD/BRL) | Annual (USD/BRL) |
|------|-------------------|------------------|
| starter | 3900 / 3900 | 37400 / 37400 |
| professional | 8900 / 8900 | 85400 / 85400 |
| business | 14900 / 14900 | 143000 / 143000 |

Lookup key format: `fastbi-<plan>-<cycle>-<currency>` (e.g. `fastbi-professional-monthly-brl`).

### Recurring charge model

The customer **pays the first period at signup** through the PaymentIntent created by the fastbi-app (monthly or annual). The Stripe Subscription is then created with a **trial/delay equal to the billing cycle** (30 days monthly, 365 days annual) so the **first recurring charge happens only at the end of the current period** — and the subscription **renews automatically** afterwards via Stripe using the stored card, off-session.

Behaviour summary:

| Charge | When | How |
|--------|------|-----|
| Signup charge (first period) | At signup | One-time PaymentIntent (fastbi-app) |
| 1st recurring charge | +30 days (monthly) / +12 months (annual) | Stripe Subscription trial end (billing anchor) |
| Subsequent renewals | Every cycle after that | Automatic, `cancel_at_period_end = false` |

The customer **never re-enters card data** — Stripe collects the saved PaymentMethod off-session for every renewal.

### Reconciliation flow

1. Background worker (or `POST /billing/reconcile`) scans `FASTBI_payment_intents` (status = `paid`)
2. Resolves organization via payment method email
3. Loads the Stripe PaymentMethod — **if it already carries a Stripe Customer, that exact customer is reused** (no duplicate customer, no 400 `This PaymentMethod was previously used without being attached to a Customer`)
4. Creates/looks up Stripe Customer only when the PaymentMethod has none
5. Attaches payment method (only if not already attached) + sets as default
6. Ensures Stripe Price exists (idempotent by lookup key)
7. Creates Stripe Subscription with trial/duration period (30 days monthly, 365 days annual) and `cancel_at_period_end = false` (auto-renew)
8. Persists subscription in `FASTBI_stripe_subscriptions` with `billing_cents`, `billing_anchor_unix` (next charge timestamp) and `status`

This flow was implemented to prove the E2E path in local production (Go API runs locally, DynamoDB is LocalStack, table names are always `FASTBI_*`).

Creation of the subscription is only the provisioning step. The worker also refreshes persisted subscriptions against Stripe on every cycle, so trial end, successful renewals, 3DS failures and `cancel_at_period_end` changes are mirrored back into DynamoDB.

### Validation & full-flow verification (tests A/B)

The entire recurring-billing process was implemented and then **verified end-to-end in the local production setup** (Go API running locally, LocalStack as production DynamoDB, Stripe test mode). Two A/B scenarios were exercised and both passed:

| Scenario | What was verified | Result |
|----------|-------------------|--------|
| **A — Customer reuse** | A PaymentMethod already attached to a Stripe Customer (with no customer row in DynamoDB) must reconcile using that exact customer — no duplicate, no Stripe 400 | ✅ passed |
| **B — Idempotent reconcile** | Running reconcile a second time must not create a duplicate subscription for the same payment method | ✅ passed |

The verification also confirmed the full production-like signup flow:

1. fastbi-app creates the Stripe Customer and attaches the PaymentMethod (removed the disallowed `customer` param from PM creation; PaymentIntent now includes `customer`)
2. The paid PaymentIntent (`FASTBI_payment_intents`) is picked up by the Go worker
3. The subscription is created in `FASTBI_stripe_subscriptions` with `cancel_at_period_end = false` and `billing_anchor_unix` pointing ~30 days (monthly) or ~365 days (annual) ahead
4. Stripe confirms status `trialing`, the saved `PaymentMethod` as default, and `cancel_at_period_end = false`

A repeatable self-check lives in `cmd/billing_e2e_check/main.go`: it simulates the signup shape, runs reconcile twice, asserts customer reuse and idempotency, and writes only transient `e2e-<uuid>` rows that are cleaned up afterwards — it never touches existing production rows.

### DynamoDB tables

- `FASTBI_stripe_customers` — PK `id(S)`, GSI `idx_organization_id(S)` — stores Stripe Customer + `organization_id` mapping
- `FASTBI_stripe_subscriptions` — PK `id(S)`, GSI `idx_organization_id(S)`, `idx_payment_method_id(S)`, `idx_status(S)` — stores the persisted Stripe Subscription
- `FASTBI_stripe_plans` — PK `id(S)`, GSI `idx_plan_lookup_key(S)` — plan catalog
- `FASTBI_stripe_events` — PK `id(S)` (Stripe event `evt_*`), GSI `idx_event_type(S,R created N)` — every webhook event received (audit + replay)

### Stripe Events (webhook)

Real-time event ingestion from the Stripe Events API. Every snapshot event (v1) delivered by Stripe is signature-verified with `STRIPE_WEBHOOK_SECRET` and persisted in `FASTBI_stripe_events` (idempotent by event id — duplicate deliveries are ignored). Known event types are then dispatched:

- `customer.subscription.created` / `customer.subscription.updated` / `customer.subscription.deleted` → applied to the persisted subscription in `FASTBI_stripe_subscriptions`
- `payment_intent.succeeded` → drives event-driven reconciliation of that single intent (same flow as the periodic worker)

All other event types are still persisted for auditing, but not dispatched. Dispatcher failures are recorded on the event row (`processed=false` + `processing_error`) so events can be reprocessed from the stored payload.

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/v1/webhooks/stripe` | Stripe webhook endpoint (public — signature-verified, never behind JWT) |

Webhook setup: create the endpoint secret in the Stripe Dashboard (snapshot events, v1) and point it to `https://<host>/api/v1/webhooks/stripe`. When `STRIPE_WEBHOOK_SECRET` is not configured the endpoint returns `503` and nothing is persisted.

### Environment variables

| Variable | Description |
|---|---|
| `STRIPE_SECRET_API_KEY` | Stripe secret key (required for billing) |
| `STRIPE_WEBHOOK_SECRET` | Stripe webhook signing secret (required for the events webhook) |
| `FASTBI_STRIPE_EVENTS_TABLE` | DynamoDB table for events (default: `FASTBI_stripe_events`) |
| `BILLING_RECONCILE_INTERVAL_MINUTES` | Reconciliation worker interval (default: `10`) |

---

## Database Schema

```sql
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Core business tables
CREATE TABLE organizations (
    id         UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name       VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE sales_records (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    amount          DECIMAL(10,2) NOT NULL,
    date            TIMESTAMP NOT NULL,
    category        VARCHAR(100),
    product_id      VARCHAR(100),
    region          VARCHAR(100),
    channel         VARCHAR(100),
    customer_segment VARCHAR(100),
    quantity        INT,
    metadata        JSONB DEFAULT '{}',
    created_at      TIMESTAMP DEFAULT NOW()
);

CREATE INDEX idx_sales_records_org_date     ON sales_records(organization_id, date);
CREATE INDEX idx_sales_records_org_category ON sales_records(organization_id, category);
CREATE INDEX idx_sales_records_org_region   ON sales_records(organization_id, region);

-- AI agent tables
CREATE TABLE agent_patterns (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    organization_id     UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    trigger_signature   TEXT NOT NULL,
    action_taken        TEXT NOT NULL,
    outcome_success     FLOAT DEFAULT 0,
    effectiveness_score FLOAT DEFAULT 0,
    created_at          TIMESTAMP DEFAULT NOW(),
    last_used_at        TIMESTAMP DEFAULT NOW()
);

CREATE TABLE agent_insights (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    insight_type    VARCHAR(50) NOT NULL,
    severity        VARCHAR(20) NOT NULL,
    title           TEXT NOT NULL,
    description     TEXT NOT NULL,
    confidence      FLOAT DEFAULT 0.5,
    metadata        JSONB DEFAULT '{}',
    created_at      TIMESTAMP DEFAULT NOW(),
    is_dismissed    BOOLEAN DEFAULT FALSE,
    dismissed_at    TIMESTAMP
);

CREATE TABLE agent_anomalies (
    id               UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    organization_id  UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    metric_name      VARCHAR(50) NOT NULL,
    dimension_name   VARCHAR(50),
    dimension_value  VARCHAR(100),
    expected_value   FLOAT NOT NULL,
    actual_value     FLOAT NOT NULL,
    deviation_zscore FLOAT NOT NULL,
    detected_at      TIMESTAMP DEFAULT NOW(),
    resolved_at      TIMESTAMP,
    resolution_action TEXT
);

-- Custom dashboard tables (queries/007–009)
CREATE TABLE dashboard_templates (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name          VARCHAR(200) NOT NULL,
    description   TEXT,
    category      VARCHAR(100),
    layout        JSONB NOT NULL DEFAULT '{}',
    widgets       JSONB NOT NULL DEFAULT '[]',
    tags          TEXT[] NOT NULL DEFAULT '{}',
    thumbnail_url TEXT,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    created_by    UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE dashboards (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    template_id     UUID REFERENCES dashboard_templates(id) ON DELETE SET NULL,
    name            VARCHAR(200) NOT NULL,
    description     TEXT,
    layout          JSONB NOT NULL DEFAULT '{}',
    is_default      BOOLEAN NOT NULL DEFAULT FALSE,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_by      UUID REFERENCES users(id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at      TIMESTAMPTZ
    -- UNIQUE (organization_id) WHERE is_default = TRUE AND deleted_at IS NULL
);

CREATE TABLE dashboard_widgets (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dashboard_id     UUID NOT NULL REFERENCES dashboards(id) ON DELETE CASCADE,
    organization_id  UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    widget_type      VARCHAR(100) NOT NULL,
    title            VARCHAR(200),
    kpi_id           UUID REFERENCES kpis(id) ON DELETE SET NULL,
    config           JSONB NOT NULL DEFAULT '{}',
    position         JSONB NOT NULL DEFAULT '{"x":0,"y":0}',
    size             JSONB NOT NULL DEFAULT '{"w":4,"h":3}',
    refresh_interval INTEGER NOT NULL DEFAULT 300,
    is_visible       BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order       INTEGER NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE agent_tasks (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    task_type       VARCHAR(50) NOT NULL,
    status          VARCHAR(20) DEFAULT 'pending',
    priority        INT DEFAULT 5,
    input_params    JSONB NOT NULL,
    output_result   JSONB,
    error_message   TEXT,
    created_at      TIMESTAMP DEFAULT NOW(),
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP
);

-- Report schedule & job tables (queries/010a, 011)
CREATE TABLE report_schedules (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id      UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    template_id          UUID         REFERENCES report_templates(id) ON DELETE SET NULL,
    name                 VARCHAR(200) NOT NULL,
    cron_expression      VARCHAR(100) NOT NULL,
    timezone             VARCHAR(100) NOT NULL DEFAULT 'UTC',
    export_format        VARCHAR(20)  NOT NULL DEFAULT 'pdf',
    language             VARCHAR(10)  NOT NULL DEFAULT 'en',
    distribution_list_id UUID,
    is_active            BOOLEAN      NOT NULL DEFAULT TRUE,
    next_run_at          TIMESTAMPTZ,
    last_run_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TYPE public.report_job_status AS ENUM (
    'queued', 'processing', 'completed', 'failed', 'retrying', 'dead_lettered'
);

CREATE TABLE report_jobs (
    id              UUID                    PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID                    NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    schedule_id     UUID                    REFERENCES report_schedules(id) ON DELETE SET NULL,
    template_id     UUID,
    status          public.report_job_status NOT NULL DEFAULT 'queued',
    priority        VARCHAR(10)             NOT NULL DEFAULT 'normal',
    attempt_count   INT                     NOT NULL DEFAULT 0,
    max_attempts    INT                     NOT NULL DEFAULT 3,
    next_retry_at   TIMESTAMPTZ,
    error_message   TEXT,
    created_at      TIMESTAMPTZ             NOT NULL DEFAULT NOW(),
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ
);

CREATE INDEX idx_report_jobs_org    ON report_jobs(organization_id);
CREATE INDEX idx_report_jobs_status ON report_jobs(status);

-- Client database connection table (queries/022)
CREATE TABLE client_database_connections (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    connection_name VARCHAR(200) NOT NULL,
    db_type         VARCHAR(50)  NOT NULL,
    host            VARCHAR(255) NOT NULL,
    port            INT          NOT NULL,
    database_name   VARCHAR(255) NOT NULL,
    username        VARCHAR(255) NOT NULL,
    password_enc    TEXT         NOT NULL,
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    last_used_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (organization_id, connection_name)
);

-- Report lifecycle tables (queries/053–057)
CREATE TABLE report_runs (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id  UUID        NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    schedule_id      UUID        REFERENCES report_schedules(id) ON DELETE SET NULL,
    job_id           UUID,
    status           VARCHAR(30) NOT NULL DEFAULT 'scheduled',
    current_stage    VARCHAR(30) NOT NULL DEFAULT 'scheduled',
    stage_started_at TIMESTAMPTZ,
    stage_metadata   JSONB,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    delivered_at     TIMESTAMPTZ,
    error_details    TEXT
);

CREATE INDEX idx_report_runs_org    ON report_runs(organization_id);
CREATE INDEX idx_report_runs_status ON report_runs(status);

CREATE TABLE report_run_stages (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id      UUID        NOT NULL REFERENCES report_runs(id) ON DELETE CASCADE,
    status      VARCHAR(30) NOT NULL,
    entered_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    exited_at   TIMESTAMPTZ,
    duration_ms BIGINT,
    metadata    JSONB
);

CREATE INDEX idx_run_stages_run_id ON report_run_stages(run_id);

-- Human-in-the-Loop review tables (queries/056–057)
CREATE TABLE report_reviews (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id      UUID        NOT NULL REFERENCES report_runs(id) ON DELETE CASCADE,
    reviewer_id UUID        NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status      VARCHAR(20) NOT NULL DEFAULT 'pending',  -- pending|approved|rejected|overridden
    reviewed_at TIMESTAMPTZ,
    comments    TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_report_reviews_run_id   ON report_reviews(run_id);
CREATE INDEX idx_report_reviews_reviewer ON report_reviews(reviewer_id);
CREATE INDEX idx_report_reviews_status   ON report_reviews(status);

CREATE TABLE report_section_overrides (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id          UUID         NOT NULL REFERENCES report_runs(id) ON DELETE CASCADE,
    section_id      VARCHAR(100) NOT NULL,
    original_text   TEXT         NOT NULL,
    override_text   TEXT         NOT NULL,
    override_by     UUID         NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    override_reason TEXT,
    overridden_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_section_overrides_run_id  ON report_section_overrides(run_id);
CREATE INDEX idx_section_overrides_section ON report_section_overrides(section_id);
CREATE INDEX idx_section_overrides_by      ON report_section_overrides(override_by);

-- Template Designer tables (queries/063–064, issue #62)
CREATE TABLE public.report_template_sections (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id  UUID        NOT NULL REFERENCES public.organizations(id) ON DELETE CASCADE,
    template_id      UUID        NOT NULL REFERENCES public.report_templates(id) ON DELETE CASCADE,
    title            VARCHAR(200),
    type             VARCHAR(30) NOT NULL
        CHECK (type IN ('narrative','kpi_summary','chart','table','executive_summary','custom_html')),
    order_index      INTEGER     NOT NULL DEFAULT 0,
    config           JSONB       NOT NULL DEFAULT '{}',
    is_optional      BOOLEAN     NOT NULL DEFAULT FALSE,
    visibility_rule  JSONB,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (template_id, order_index)
);

CREATE INDEX idx_rts_org_id       ON public.report_template_sections(organization_id);
CREATE INDEX idx_rts_template_id  ON public.report_template_sections(template_id);
CREATE INDEX idx_rts_tmpl_order   ON public.report_template_sections(template_id, order_index);

CREATE TABLE public.report_template_widgets (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID        NOT NULL REFERENCES public.organizations(id) ON DELETE CASCADE,
    section_id      UUID        NOT NULL REFERENCES public.report_template_sections(id) ON DELETE CASCADE,
    title           VARCHAR(200),
    widget_type     VARCHAR(30) NOT NULL,
    order_index     INTEGER     NOT NULL DEFAULT 0,
    data_binding    JSONB       NOT NULL DEFAULT '{}',
    style_config    JSONB       NOT NULL DEFAULT '{}',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (section_id, order_index)
);

CREATE INDEX idx_rtw_org_id      ON public.report_template_widgets(organization_id);
CREATE INDEX idx_rtw_section_id  ON public.report_template_widgets(section_id);
CREATE INDEX idx_rtw_sect_order  ON public.report_template_widgets(section_id, order_index);

-- Template Library tables (queries/065–066, issue #63)
CREATE TABLE public.report_template_versions
(
    id                uuid        NOT NULL DEFAULT gen_random_uuid(),
    organization_id   uuid        NOT NULL,
    template_id       uuid        NOT NULL,
    version           integer     NOT NULL,
    sections_snapshot jsonb       NOT NULL DEFAULT '{}'::jsonb,
    changed_by        varchar(255),
    change_summary    text,
    created_at        timestamptz NOT NULL DEFAULT NOW(),

    CONSTRAINT report_template_versions_pkey PRIMARY KEY (id),
    CONSTRAINT report_template_versions_template_version_unique
        UNIQUE (template_id, version),
    CONSTRAINT report_template_versions_organization_id_fkey
        FOREIGN KEY (organization_id) REFERENCES public.organizations (id)
        ON DELETE CASCADE,
    CONSTRAINT report_template_versions_template_id_fkey
        FOREIGN KEY (template_id) REFERENCES public.report_templates (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_rtv_organization_id ON public.report_template_versions (organization_id);
CREATE INDEX idx_rtv_template_id     ON public.report_template_versions (template_id);
CREATE INDEX idx_rtv_template_version
    ON public.report_template_versions (template_id ASC, version ASC);

-- One catalog row per template; never alters report_templates so existing INSERTs remain intact
CREATE TABLE public.report_template_catalog
(
    id                  uuid        NOT NULL DEFAULT gen_random_uuid(),
    organization_id     uuid        NOT NULL,
    template_id         uuid        NOT NULL,
    scope               varchar(20) NOT NULL DEFAULT 'organization',
    industry_tag        varchar(100),
    preview_url         text,
    usage_count         integer     NOT NULL DEFAULT 0,
    current_version     integer     NOT NULL DEFAULT 1,
    source_template_id  uuid,
    source_version      integer,
    created_at          timestamptz NOT NULL DEFAULT NOW(),
    updated_at          timestamptz NOT NULL DEFAULT NOW(),

    CONSTRAINT report_template_catalog_pkey PRIMARY KEY (id),
    CONSTRAINT report_template_catalog_template_id_unique UNIQUE (template_id),
    CONSTRAINT report_template_catalog_scope_check
        CHECK (scope IN ('platform', 'organization')),
    CONSTRAINT report_template_catalog_organization_id_fkey
        FOREIGN KEY (organization_id) REFERENCES public.organizations (id)
        ON DELETE CASCADE,
    CONSTRAINT report_template_catalog_template_id_fkey
        FOREIGN KEY (template_id) REFERENCES public.report_templates (id)
        ON DELETE CASCADE,
    CONSTRAINT report_template_catalog_source_template_fkey
        FOREIGN KEY (source_template_id) REFERENCES public.report_templates (id)
        ON DELETE SET NULL
);

CREATE INDEX idx_rtcat_organization_id ON public.report_template_catalog (organization_id);
CREATE INDEX idx_rtcat_template_id     ON public.report_template_catalog (template_id);
CREATE INDEX idx_rtcat_scope           ON public.report_template_catalog (scope);
CREATE INDEX idx_rtcat_org_scope
    ON public.report_template_catalog (organization_id ASC, scope ASC);
```

---

## File Structure

```
FastBi-API-Go/
├── cmd/
│   └── main.go                          # bootstrap, routes, middleware
├── controllers/
│   ├── auth_controller.go
│   ├── kpi_controller.go
│   ├── gross_margin_controller.go
│   ├── revenue_report_controller.go
│   ├── analysis_controller.go
│   ├── accounting_controller.go
│   ├── sales_analyzer_controller.go
│   ├── ml_controller.go
│   ├── dashboard_controller.go          # CRUD /dashboards + /dashboards/templates
│   ├── report_schedule_controller.go    # CRUD /reports/schedules + trigger
│   ├── report_job_controller.go         # GET /reports/jobs + retry
│   ├── knowledge_base_controller.go     # GET/POST /reports/knowledge-base
│   ├── report_narrative_controller.go   # POST/GET /reports/narratives
│   ├── report_run_controller.go         # CRUD /reports/runs + SSE stream
│   ├── report_review_controller.go              # GET/POST/PUT /reports/runs/:id/review[/…]
│   ├── report_template_section_controller.go   # CRUD /report-templates/:name/sections + widgets
│   ├── report_template_library_controller.go   # CRUD /reports/templates + versions + clone + rollback
│   ├── client_connection_controller.go         # CRUD /connections + query execution
│   │
│   ├── stream_controller.go             # GET /stream/events, /stream/health
│   ├── kpi_stream_controller.go         # GET /stream/kpis[/:id]
│   ├── anomaly_stream_controller.go     # GET/POST /stream/anomalies
│   ├── pipeline_controller.go           # CRUD /stream/pipelines
│   ├── metrics_controller.go            # GET /stream/metrics[/snapshot]
│   └── report_stream_controller.go      # POST/GET /stream/reports
│
├── services/
│   ├── contracts/
│   │   ├── ai/                          # AI engine interfaces + types
│   │   ├── mcp-contracts/               # MCP coordinator interface
│   │   ├── reporting/                   # Report lifecycle contracts
│   │   │   ├── report_run_contract.go   # RunStatus, ReportRunDTO, TransitionRequest
│   │   │   ├── knowledge_base_contract.go # ReportingRAGService, ContextDocument
│   │   │   ├── narrative_contract.go    # NarrativeSection, Claim, data-integrity types
│   │   │   └── review_contract.go       # ReviewStatus, ReportReviewDTO, SectionOverrideDTO
│   │   └── streaming/                   # Streaming interfaces + types
│   │       ├── event_bus_contract.go    # EventBus, StreamEvent, topics
│   │       ├── sse_contract.go          # SSEManager
│   │       ├── kpi_stream_contract.go
│   │       ├── anomaly_stream_contract.go
│   │       ├── pipeline_contract.go     # PipelineDefinition, WindowConfig
│   │       ├── metrics_contract.go      # MetricsSnapshot, PathMetric
│   │       ├── report_stream_contract.go # ReportJob
│   │       └── message_broker_contract.go
│   │
│   └── implementations/
│       ├── ai/                          # AI engine (Planner, Reasoner, Executor…)
│       ├── dashboard/                   # DashboardService (templates, dashboards, widgets)
│       ├── kpis/                        # KPIService, GrossMarginService
│       ├── mcp-impl/                    # AgentCoordinator
│       ├── report_schedule/             # ReportScheduleService + CronEvaluator (issue #53)
│       │   ├── report_schedule_service.go
│       │   ├── cron_evaluator.go
│       │   └── report_schedule_service_test.go
│       ├── report_queue/               # ReportJobQueueService — priority queues + DLQ (issue #54)
│       │   ├── report_job_queue_service.go
│       │   └── report_job_queue_service_test.go
│       ├── report_run/                  # ReportRunStateMachineService (issue #55)
│       │   ├── state_machine.go              # Transition, WithUsageTracker → IncrementUsageCount on Delivered
│       │   └── state_machine_test.go         # transition table + 3 usage tracker wiring tests
│       ├── report_knowledge_base/       # ReportingRAGService — TF-IDF index (issue #56)
│       │   └── reporting_rag_engine.go
│       ├── report_narrative/            # ReportNarrativeService — hallucination guard (issue #57)
│       │   ├── narrative_service.go
│       │   ├── citation_builder.go
│       │   ├── context_retriever.go
│       │   ├── data_verifier.go
│       │   └── text_composer.go
│       ├── report_review/               # ReportReviewService — approve/reject/override (issue #58)
│       │   ├── review_service.go
│       │   └── review_service_test.go
│       ├── report_template_section/     # TemplateSectionService — sections + widgets (issue #62)
│       │   ├── template_section_service.go       # CRUD, reorder, KPI validation, narrative feed
│       │   ├── visibility_evaluator.go            # recursive JSON visibility rule engine
│       │   ├── template_section_service_test.go   # 44+ go-sqlmock tests
│       │   └── visibility_evaluator_test.go       # 28 unit tests (all operators + compounds)
│       ├── report_template_library/     # TemplateLibraryService — versioning, cloning, scoped library (issue #63)
│       │   ├── template_library_service.go        # ListTemplates, Create/Update/Clone/Rollback + version history
│       │   └── template_library_service_test.go   # 26 go-sqlmock tests
│       ├── streaming/
│       │   ├── event_bus_impl.go        # channel-based pub/sub broker
│       │   ├── sse_manager_impl.go      # per-client stream fan-out
│       │   ├── kpi_stream_impl.go       # PostgreSQL LISTEN/NOTIFY + direct publish
│       │   ├── anomaly_stream_impl.go   # wraps AnomalyDetector
│       │   ├── pipeline_impl.go         # pipeline registry + runner
│       │   ├── window_impl.go           # tumbling + sliding windows
│       │   ├── metrics_collector_impl.go # ring buffer + ticker
│       │   ├── report_stream_impl.go    # async job manager
│       │   ├── rabbitmq_impl.go         # AMQP 0-9-1 broker (amqp091-go)
│       │   └── distributed_coordinator_impl.go
│       └── *.go                         # other business services
│
├── initializers/
│   ├── database.go
│   ├── migrations.go
│   ├── services.go                      # DI container (30+ services)
│   └── validations.go
│
├── domain/entities/                     # GORM database models
├── internal/shared/                     # multi-DB drivers
├── internal/types/                      # CPF, CNPJ validators
├── queries/                             # SQL scripts (run once against the database)
│   ├── 001_tbl.sql                      # KPI enums
│   ├── 002_tbl.sql                      # kpi_history
│   ├── 003_indexes.sql
│   ├── 004_customers_tbl.sql
│   ├── 005_financial_transactions_tbl.sql
│   ├── 006_products_tbl.sql
│   ├── 007_dashboard_templates_tbl.sql  # global dashboard templates
│   ├── 008_dashboards_tbl.sql           # organization-scoped dashboards
│   ├── 009_dashboard_widgets_tbl.sql    # dashboard widget panels
│   ├── 010a_report_schedules_tbl.sql    # report schedules (CRON config)
│   ├── 011_report_jobs_tbl.sql          # report job queue (priority + DLQ status)
│   ├── 022_client_database_connections.sql  # external DB connection registry
│   ├── 053_report_runs_tbl.sql          # report_runs + report_run_stages
│   ├── 054_report_knowledge_base_tbl.sql    # TF-IDF knowledge base index
│   ├── 055_report_narrative_sections_tbl.sql  # per-section narrative storage
│   ├── 056_report_reviews_tbl.sql       # report_reviews audit table
│   ├── 057_report_section_overrides_tbl.sql  # immutable section override log
│   ├── 063_report_template_sections_tbl.sql  # template sections (typed, ordered, visibility)
│   ├── 064_report_template_widgets_tbl.sql   # section widgets (data_binding, style_config)
│   ├── 065_report_template_versions_tbl.sql  # immutable version snapshots (organization_id FK)
│   ├── 066_report_template_catalog_tbl.sql   # library metadata: scope, industry_tag, usage_count
│   ├── kpi_values_tl.sql
│   └── ai/                             # AI agent tables
├── integration/
│   └── template_library_integration_test.go  # 6 integration tests (issue #63 DoD)
├── security/
│   └── template_library_security_test.go     # 12 security tests (issue #63)
├── go.mod
└── go.sum
```

---

## Testing

The project separates tests into three layers:

| Layer | Tool | Command | Purpose |
|---|---|---|---|
| Unit | `go-sqlmock` | `go test ./...` | Service logic against mocked SQL |
| Security | `go-sqlmock` | `go test ./security/...` | Vulnerability and boundary checks |
| Integration | `embedded-postgres` | `go test -tags integration ./integration/...` | Full SQL flow against a real PostgreSQL engine |

### Unit Tests

Unit tests use [`go-sqlmock`](https://github.com/DATA-DOG/go-sqlmock) to intercept SQL calls without any database process. They run as part of the standard test suite:

```bash
go test ./...
```

Current coverage:

| Package | Tests | Notes |
|---|---|---|
| `report_schedule` | — | state machine coverage |
| `report_queue` | — | priority queue + DLQ |
| `report_review` | — | approve/reject/override |
| `report_template_section` | 44+ | sections, widgets, visibility evaluator |
| `report_template_library` | 26 | versioning, clone, rollback, scoping |

### Security Tests

Security tests live in `security/` and use `go-sqlmock`. They document known vulnerabilities (marked `t.Logf`) and enforce hard blocks (marked `require.Error`):

```bash
go test ./security/...
```

Issue #63 security coverage (12 tests):

| Test | Severity | Status |
|---|---|---|
| Any org can create platform-scoped template | INFO | Allowed ✅ |
| Cross-tenant clone IDOR | HIGH | Documented |
| DoS via oversized snapshot on rollback | MEDIUM | Blocked ✅ |
| DoS via oversized snapshot on clone (sections) | MEDIUM | Blocked ✅ |
| DoS via oversized snapshot on clone (widgets) | MEDIUM | Blocked ✅ |
| Platform scope enforcement (any org allowed) | INFO | Verified ✅ |
| Version history scoped by `organization_id` | HIGH | Blocked ✅ |

### Integration Tests

Integration tests are gated by the `integration` build tag and use [`embedded-postgres`](https://github.com/fergusstrange/embedded-postgres) to spin up a real PostgreSQL 18 process in a temporary directory. **No Docker and no external database connection are required.** Data is discarded after every run.

```bash
go test -tags integration -timeout 120s ./integration/...
```

On first run, `embedded-postgres` downloads the PostgreSQL binary once and caches it at `~/.embedded-postgres-go/`. Subsequent runs are instant.

**Covered scenarios (6 tests — issue #63 Definition of Done):**

| Test | What it verifies |
|---|---|
| `TestIntegration_Versioning_EveryUpdateCreatesImmutableVersion` | Every `UpdateTemplate` call creates a new immutable version row; `current_version` increments correctly |
| `TestIntegration_Rollback_IsVersioned_RestoresSnapshot` | Rollback restores the section snapshot to the target version and is itself recorded as a new version; no history is ever deleted |
| `TestIntegration_Clone_PlatformTemplate_CustomizeVerifySourceUnchanged` | **(DoD)** Clone a platform template → add sections to clone → verify source still has original sections, no version history, `current_version = 1` |
| `TestIntegration_PlatformScope_AdminRequired` | Non-admin cannot create or modify platform-scoped templates; admin can |
| `TestIntegration_UsageCount_Increments` | `IncrementUsageCount` correctly updates the catalog `usage_count` field |
| `TestIntegration_OrgIsolation_VersionHistory` | Two organizations with templates of the same name each see only their own version history |

> **Note:** Integration tests use port `19876` locally. If this port is already in use, change the `Port(19876)` value in `integration/template_library_integration_test.go`.

---

## Configuration

All configuration is loaded from environment variables (`.env`):

| Variable | Description | Default |
|---|---|---|
| `DB_HOST` | PostgreSQL host | — |
| `DB_PORT` | PostgreSQL port | `5432` |
| `DB_USER` | Database user | — |
| `DB_PASSWORD` | Database password | — |
| `DB_NAME` | Database name | — |
| `DB_SSL_MODE` | SSL mode | `require` |
| `DB_TIMEZONE` | Timezone | `UTC` |
| `JWT_SECRET` | JWT signing secret | — |
| `CLIENT_ID_1..15` | API client IDs | — |
| `SECRET_1..15` | API client secrets | — |
| `RABBITMQ_CLOUD_URL` | AMQP connection URL | no-op if empty |
| `STRIPE_API_KEY` | Stripe payments key | — |
| `SWAGGER_USER` | Swagger basic auth user | public if empty |
| `SWAGGER_PASSWORD` | Swagger basic auth password | public if empty |
| `PORT` | HTTP listen port | `3050` |

---

## Deployment

### Requirements

- Go 1.26+
- PostgreSQL 14+ (with `uuid-ossp` extension)
- RabbitMQ (optional — streaming works without it)

### First-time setup

```bash
# Install dependencies (includes RabbitMQ amqp client)
go mod tidy

# Copy and fill environment variables
cp .env.example .env

# Run the server
go run ./cmd/main.go
```

### Swagger UI

Available at `http://localhost:5060/swagger/index.html` (protected by `SWAGGER_USER` / `SWAGGER_PASSWORD`).

> **Note:** the endpoint returns `401` without authentication, so the browser will not open it directly. Use the credentials below.

```bash
# With Basic Auth (from env: SWAGGER_USER / SWAGGER_PASSWORD)
curl -u 'admin:Glskd555545454' http://localhost:5060/swagger/index.html

# Check HTTP status only
curl -u 'admin:Glskd555545454' -o /dev/null -w '%{http_code}\n' http://localhost:5060/swagger/index.html
```

### Scaling

| Concern | Approach |
|---|---|
| More concurrent SSE clients | EventBus fanout is O(subscribers); each stream uses a 256-event buffered channel |
| Higher analytics throughput | Increase MCP worker pool size in `agent_coordinator_impl.go` |
| Multi-instance deployment | Enable RabbitMQ (`RABBITMQ_CLOUD_URL`) for cross-instance event routing |
| Database connections | Adjust `MaxOpenConns` in `initializers/database.go` (default: 50) |
| Concurrent CSV imports | Change `maxConcurrentImports` in `services/implementations/csv_import_service.go` (default: 20); requests beyond the cap queue and are released as slots free up |

### Key design properties

- **Plug-and-play** — each streaming module connects to EventBus independently; no existing service is modified
- **No LLM dependencies** — all AI is pure Go statistical / rule-based (TF-IDF RAG, template-driven narratives, Z-score anomaly detection)
- **Multi-tenant** — every record and event is isolated by `organization_id`
- **Private dashboards** — org dashboards are never shared; templates are global but the derived dashboards are fully owned by the creating organization
- **Template Designer** — structured section + widget composition without exposing UUIDs; addressed by `order_index` integers; atomic reorder via negative-staging technique
- **Template Library** — immutable version history on every PUT; rollback is itself versioned; clones are fully independent with `source_template_id` traceability; platform/organization scope separation
- **Visibility rules** — declarative JSON conditions (`eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `in`) with recursive `and`/`or` compounds evaluated at render time
- **KPI binding validation** — widget `data_binding` references validated against `public.kpis` before persistence; unsatisfied codes return 422
- **Hallucination guard** — narrative claims that deviate more than ±5% from the source record are flagged before reaching the human reviewer
- **Immutable audit trail** — section overrides always preserve the original AI text; review actions are append-only records
- **Graceful degradation** — RabbitMQ unavailable → local-only operation; KPI trigger failure → direct publish still works
- **SSE heartbeat** — 15-second keep-alive comment on every SSE connection prevents proxy timeouts


### How create container

```bash
docker run -d \
  --name fastbi-api \
  --env-file .env \
  -p 3050:3050 \
  docker-image:latest
```
