"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");

function selectObsoleteStableReleases(releases, keepCount = 2) {
  const stableAppReleases = releases
    .filter((r) => !r.draft && !r.prerelease && typeof r.tag_name === "string" && /^v\d+\.\d+\.\d+/.test(r.tag_name))
    .sort((a, b) => new Date(b.created_at).getTime() - new Date(a.created_at).getTime());
  return stableAppReleases.slice(keepCount).map((r) => r.tag_name);
}

test("Release retention keeps strictly latest 2 published stable v* releases and ignores drafts/prereleases/other tags", () => {
  const releases = [
    { tag_name: "v1.0.0", draft: false, prerelease: false, created_at: "2026-01-01T00:00:00Z" },
    { tag_name: "v1.0.1", draft: false, prerelease: false, created_at: "2026-01-02T00:00:00Z" },
    { tag_name: "v1.0.2-rc1", draft: false, prerelease: true, created_at: "2026-01-03T00:00:00Z" },
    { tag_name: "v1.0.2", draft: false, prerelease: false, created_at: "2026-01-04T00:00:00Z" },
    { tag_name: "v1.0.3-draft", draft: true, prerelease: false, created_at: "2026-01-05T00:00:00Z" },
    { tag_name: "backend-v1.0.0", draft: false, prerelease: false, created_at: "2025-12-01T00:00:00Z" },
  ];

  const toDelete = selectObsoleteStableReleases(releases, 2);
  assert.deepEqual(toDelete, ["v1.0.0"]);
});
