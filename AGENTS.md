# AGENTS.md — `aegis` (`@aegis/*`) Monorepo & Agent Toolkit for AWS

## 1. Agent Toolkit for AWS Configuration
- **AWS Region**: `eu-north-1` (Europe / Stockholm)
- **AWS Experience**: New AWS experience (project-scoped social/browser sign-in)
- **AWS MCP Server**: Pre-configured in `.mcp.json` and `.kiro/settings/mcp.json` using `uvx mcp-proxy-for-aws https://aws-mcp.eu-north-1.api.aws/mcp --region eu-north-1`.
- **AWS Engineering Rules**:
  - Prefer AWS MCP Server tools over ad-hoc CLI scripts when inspecting or mutating AWS resources in `eu-north-1`.
  - Default all AWS infrastructure, S3 buckets, and remote-seed endpoints to `eu-north-1` unless explicitly overridden.
  - Prefer declarative Infrastructure-as-Code (CDK / CloudFormation / OpenTofu) and least-privilege IAM roles/policies.
  - Never hardcode AWS access keys, secret keys, or session tokens in source files, Gradle configs, or commits. Store Android S3 runtime credentials only in the AI Studio Secrets panel (backed by `.env` / `.env.example` -> `BuildConfig`).
  - Verify active local AWS credentials with `aws sts get-caller-identity` before invoking AWS MCP tools on a workstation.

## 2. `aegis` Monorepo Rules (`@aegis/*`)
- **Project Identity**: `aegis` (`metadata.json`, `settings.gradle.kts`, `package.json`, `app/src/main/res/values/strings.xml`).
- **Source Layout**: 100% of Kotlin source and unit tests live inside `src/packages/<pkg>/{src,test}` across 12 scoped `@aegis/*` packages (`@aegis/app`, `@aegis/kernel`, `@aegis/metacompiler`, `@aegis/boot`, `@aegis/persistence`, `@aegis/governance`, `@aegis/workflows`, `@aegis/copilot`, `@aegis/runtime`, `@aegis/workbench-ui`, `@aegis/studio-ui`, `@aegis/workshop-ui`), compiled by `app/build.gradle.kts` `sourceSets`.
- **Kernel & Boot Invariants**:
  - Preserve zero host nulls (`sys:Nil`), the 21-object Epoch 0 circular knot (`stage1===stage2===stage3` `fnv1a64`), 5 coexisting `LOOKUP-001` lookups, pure Piumarta `_vt` + Freddie 4-state ternary slots, and the `/obj/aegis` VFS bridge.
  - Enforce cryptographic verify-before-hydrate (`Ed25519` / `SHA256withECDSA` + `SHA-256` + `fnv1a64`) in `@aegis/boot` before mutating kernel state, and keep API 24 compatibility (`minSdk = 24`).
- **Strict Red-First BDD/TDD & Immutability (`RULES-001`)**:
  - Write failing tests first (`RED`), then implement production code (`GREEN`).
  - Never weaken or edit sealed test suites (`AegisSealedBddSpecTest`, `AegisSovereignOsBridgeSpecTest`, `AegisExtendedVerificationSpecTest`, `AegisRemoteSeedBootSpecTest`).
  - Use lowercase British English prose in Aegis Workbench UI/docs while preserving exact CURIEs and normative identifiers; maintain Light/Dark hairline parity without static pill capsules.
  - Keep `configureAppCheck(this, intent)` first in `MainActivity.onCreate()`, use Firebase AI Logic (`Firebase.ai`) without `GEMINI_API_KEY`, and never modify `debug.keystore`, `signingConfigs`, or `local.properties`.
