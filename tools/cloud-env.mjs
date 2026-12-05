#!/usr/bin/env node
// Reports which ExtraOrbital-provisioned backend resources the current environment holds,
// and owns the declaration block that `.env.example` publishes.
//
// The Android app never ships these credentials: `app/build.gradle.kts` reads the same
// variables and compiles only non-secret capability flags into `BuildConfig`. Run this after
// exporting the env file to confirm provisioning landed before building the APK:
//
//   set -a && . ./.env && set +a && node tools/cloud-env.mjs
//
// `node tools/cloud-env.mjs --template` prints the empty declarations for `.env.example`.
//
// Exit codes: 0 when every resource is either fully configured or fully absent,
// 1 when a resource is only partially configured (a missing companion variable).

/** Resource groups declared in `.env.example`, in the order the CLI provisions them. */
const resources = [
  { capability: "CLOUD_DATABASE_CONFIGURED", label: "Postgres database", variables: ["POSTGRES_URL"] },
  { capability: "CLOUD_CACHE_CONFIGURED", label: "Redis cache", variables: ["REDIS_URL"] },
  {
    capability: "CLOUD_STORAGE_CONFIGURED",
    label: "S3 storage",
    variables: ["S3_BUCKET", "S3_ENDPOINT", "S3_REGION", "S3_ACCESS_KEY_ID", "S3_SECRET_ACCESS_KEY"],
  },
  {
    capability: "CLOUD_AI_CONFIGURED",
    label: "AI Gateway",
    variables: ["OPENROUTER_BASE_URL", "OPENROUTER_API_KEY"],
  },
];

/** The declarations `.env.example` publishes; every value stays empty on purpose. */
const ENV_TEMPLATE = `
POSTGRES_URL=
REDIS_URL=
S3_BUCKET=
S3_ENDPOINT=
S3_REGION=
S3_ACCESS_KEY_ID=
S3_SECRET_ACCESS_KEY=
OPENROUTER_BASE_URL=
OPENROUTER_API_KEY=
`;

function declaredVariables() {
  return resources.flatMap((resource) => resource.variables);
}

/** True when the template declares exactly the variables the resource groups use. */
function templateMatchesResources() {
  const fromTemplate = ENV_TEMPLATE.split("\n")
    .map((line) => line.trim())
    .filter((line) => line !== "")
    .map((line) => line.split("=")[0]);
  const expected = declaredVariables();
  return fromTemplate.length === expected.length && fromTemplate.every((name, index) => name === expected[index]);
}

function isConfigured(name) {
  const value = process.env[name];
  return typeof value === "string" && value.trim() !== "";
}

if (process.argv.includes("--template")) {
  if (!templateMatchesResources()) {
    console.error("The declaration template no longer matches the declared resource variables.");
    process.exitCode = 1;
  } else {
    console.log(ENV_TEMPLATE.trim());
  }
} else {
  const report = resources.map((resource) => {
    const missing = resource.variables.filter((name) => !isConfigured(name));
    return {
      ...resource,
      missing,
      configured: missing.length === 0,
      partial: missing.length > 0 && missing.length < resource.variables.length,
    };
  });

  const width = Math.max(...report.map((row) => row.label.length));
  for (const row of report) {
    const state = row.configured ? "configured" : row.partial ? "partial" : "not provisioned";
    const detail = row.missing.length === 0 ? "" : `  (missing: ${row.missing.join(", ")})`;
    console.log(`${row.label.padEnd(width)}  ${state}${detail}`);
  }

  const aiEndpoint = process.env.OPENROUTER_BASE_URL?.trim();
  if (aiEndpoint) {
    console.log(`AI Gateway endpoint: ${aiEndpoint}`);
  }

  const partial = report.filter((row) => row.partial);
  for (const row of partial) {
    console.error(`${row.label} is incomplete, so ${row.capability} stays false in the build.`);
  }
  process.exitCode = partial.length === 0 ? 0 : 1;
}
