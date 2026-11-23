# aegis monorepo — environment & aws setup guide

this document defines the required aws, s3 persistence, agent toolkit, and operational environment variables for the **`aegis`** (`@aegis/*`) monorepo (`src/packages/*`), together with sane defaults targeting **`eu-north-1`** (europe / stockholm).

---

## 1. app runtime — aws s3 persistence (`@aegis/persistence` & `@aegis/boot`)

the android runtime reads s3 configuration through the secrets gradle plugin (`BuildConfig.S3_*`) sourced from `.env` (populated via the **Secrets panel in AI Studio**) with defaults declared in `.env.example`.

> **important:** never place secrets in `local.properties` and never commit a populated `.env` file to version control.

| variable | required for live s3 | sane default | purpose |
|---|---|---|---|
| `S3_BUCKET_NAME` | **yes** | `aegis-sovereign-seed-eu-north-1` *(replace with your globally unique bucket name)* | target s3 bucket storing dual-ledger `W3C PROV` snapshots, 137-doc markdown exports, and 7-artifact packaged os bundles |
| `S3_REGION` | optional | `eu-north-1` | aws region used for SigV4 request signing (`@aegis/persistence`) and remote-seed endpoints (`@aegis/boot`) |
| `S3_ENDPOINT` | optional | `https://s3.eu-north-1.amazonaws.com` | s3 api base url (or compatible minio / cloudflare r2 / localstack endpoint) |
| `S3_KEY_PREFIX` | optional | `aegis/` | object key prefix inside the bucket for all aegis runtime artefacts |
| `S3_ACCESS_KEY_ID` | **yes** | `S3_ACCESS_KEY_ID_DEFAULT_VALUE` *(set your least-privilege iam access key id in Secrets panel)* | iam access key id scoped to `s3:GetObject`, `s3:PutObject`, and `s3:ListBucket` on `S3_BUCKET_NAME` |
| `S3_SECRET_ACCESS_KEY` | **yes** | `S3_SECRET_ACCESS_KEY_DEFAULT_VALUE` *(set your matching iam secret key in Secrets panel)* | iam secret access key paired with `S3_ACCESS_KEY_ID` for aws SigV4 signing |

### fallback behaviour
when `S3_BUCKET_NAME`, `S3_ACCESS_KEY_ID`, or `S3_SECRET_ACCESS_KEY` remain blank or retain their `*_DEFAULT_VALUE` placeholders, `CompositeS3PersistenceAdapter` operates cleanly in local write-through mode (`filesDir/aegis-workspace/`) with zero runtime crashes.

### ai studio secrets panel template
```properties
S3_BUCKET_NAME=aegis-sovereign-seed-eu-north-1
S3_REGION=eu-north-1
S3_ENDPOINT=https://s3.eu-north-1.amazonaws.com
S3_KEY_PREFIX=aegis/
S3_ACCESS_KEY_ID=<YOUR_IAM_ACCESS_KEY_ID>
S3_SECRET_ACCESS_KEY=<YOUR_IAM_SECRET_ACCESS_KEY>
```

---

## 2. agent toolkit for aws & operational iam (`eu-north-1`)

these operational variables govern local workstation workflows, **Agent Toolkit for AWS** (`.mcp.json` and `.kiro/settings/mcp.json`), and delegated agent execution roles under the **new aws experience**.

| variable | required | sane default | purpose |
|---|---|---|---|
| `AWS_REGION` | **yes** | `eu-north-1` | primary aws sdk and mcp proxy target region |
| `AWS_DEFAULT_REGION` | optional | `eu-north-1` | default region for aws cli v2.35+ commands |
| `AWS_PROFILE` | optional | `default` | aws cli profile initialised via `aws configure agent-toolkit` (uses short-lived credentials under the new aws experience) |
| `AWS_AGENT_RUNTIME_ROLE_ARN` | **yes** *(for delegated agent / bedrock / ci runs)* | `arn:aws:iam::123456789012:role/aegis-agent-runtime-eu-north-1` *(replace `123456789012` with your 12-digit aws account id)* | least-privilege iam execution role assumed by automated aegis agents, remote-seed publishers, and ci pipelines |

### shell initialisation snippet (local workstation & ci)
```bash
export AWS_REGION="eu-north-1"
export AWS_DEFAULT_REGION="eu-north-1"
export AWS_PROFILE="default"
export AWS_AGENT_RUNTIME_ROLE_ARN="arn:aws:iam::<YOUR_AWS_ACCOUNT_ID>:role/aegis-agent-runtime-eu-north-1"

# verify active local session before invoking aws mcp tools
aws sts get-caller-identity --region "$AWS_REGION"
```

### recommended least-privilege iam policy for `AWS_AGENT_RUNTIME_ROLE_ARN`
scope the runtime role strictly to the target `aegis` bucket and prefix in `eu-north-1`:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "AegisBucketList",
      "Effect": "Allow",
      "Action": ["s3:ListBucket"],
      "Resource": "arn:aws:s3:::aegis-sovereign-seed-eu-north-1",
      "Condition": {
        "StringLike": {
          "s3:prefix": ["aegis/*", "sovereign-system-packs/*"]
        }
      }
    },
    {
      "Sid": "AegisObjectReadWrite",
      "Effect": "Allow",
      "Action": ["s3:GetObject", "s3:PutObject"],
      "Resource": [
        "arn:aws:s3:::aegis-sovereign-seed-eu-north-1/aegis/*",
        "arn:aws:s3:::aegis-sovereign-seed-eu-north-1/sovereign-system-packs/*"
      ]
    }
  ]
}
```

---

## 3. optional — android release signing (ci / google play only)

debug builds and the ai studio streaming preview automatically use `debug.keystore` and require none of these variables. set them only when signing release apks or aabs in ci:

| variable | sane default | purpose |
|---|---|---|
| `KEYSTORE_PATH` | `./my-upload-key.jks` | path to the android release upload keystore |
| `STORE_PASSWORD` | *(set in ci secret store)* | password for the upload keystore |
| `KEY_PASSWORD` | *(set in ci secret store)* | password for the `upload` key alias |

---

## 4. variables intentionally not required

- **`GEMINI_API_KEY`**: not needed and must **not** be added to `.env.example`. `@aegis/copilot` invokes Gemini via **Firebase AI Logic** (`Firebase.ai`) authenticated through **Firebase App Check** (`configureAppCheck(this, intent)` in `MainActivity.onCreate()`).
- **`FIREBASE_APPCHECK_DEBUG_TOKEN`**: ignored by the secrets plugin and managed automatically during debug runs.

---

## 5. security notice for android prototype builds

android apks can be decompiled, and any third-party credentials injected into `BuildConfig` via `.env` / the **Secrets panel in AI Studio** can be extracted from the packaged binary:

- **prototype / internal testing**: use a tightly scoped iam user restricted only to your non-production `aegis` bucket and **do not share the generated apk publicly**.
- **production deployments**: replace static client iam keys with a short-lived pre-signed url or sts credential-vending backend running under `AWS_AGENT_RUNTIME_ROLE_ARN`.

---

## 6. checked-in key skeletons

every variable in this guide has a checked-in skeleton template (zero live credentials) plus a typed kotlin validator in `@aegis/persistence`:

| skeleton file | keys covered |
|---|---|
| `.env.example` | `S3_BUCKET_NAME`, `S3_REGION`, `S3_ENDPOINT`, `S3_KEY_PREFIX`, `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`, `AWS_REGION`, `AWS_DEFAULT_REGION`, `AWS_PROFILE`, `AWS_AGENT_RUNTIME_ROLE_ARN` |
| `config/env/aws-runtime.env.example` | shell `export` skeleton for `AWS_REGION`, `AWS_DEFAULT_REGION`, `AWS_PROFILE`, `AWS_AGENT_RUNTIME_ROLE_ARN`, and all `S3_*` keys |
| `config/env/ci-release.env.example` | ci-only release signing skeleton for `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` |
| `config/aws/s3-bucket-config.skeleton.json` | s3 bucket provisioning skeleton (`S3_BUCKET_NAME`, `S3_REGION`, `S3_ENDPOINT`, `S3_KEY_PREFIX`) |
| `config/aws/iam-s3-user-policy.skeleton.json` | least-privilege iam policy skeleton for `S3_ACCESS_KEY_ID` & `S3_SECRET_ACCESS_KEY` |
| `config/aws/iam-agent-runtime-role.skeleton.json` | iam role trust + inline permissions skeleton for `AWS_AGENT_RUNTIME_ROLE_ARN` |
| `src/packages/persistence/src/com/example/studio/persistence/AegisEnvironmentSkeleton.kt` | typed kotlin registry (`AegisEnvironmentSkeleton`) auditing all 13 keys from `BuildConfig` with secret masking |

