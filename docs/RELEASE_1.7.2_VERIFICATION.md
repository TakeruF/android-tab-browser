# Nagi 1.7.2 verification

Date: 2026-12-06. Candidate: **1.7.2 / code 30**.

## Release preflight

Live official Play API reads found highest uploaded code **29** across all
bundles, APKs and tracks. Production 1.7.1/code 29 is PUBLISHED according to the
independent release lifecycle. The existing 177 production countries and other
tracks are retained. The read-only preflight edit was deleted without saving.

The original dirty development checkout is preserved. The candidate is prepared
in an isolated release worktree from `origin/main`, with separate commits for
phone/icons, native links/downloads, and current-page actions/recent searches.
Six equivalent release-note blocks are each within Play's 500-character limit.

## Checks still pending

Clean-source build/tests, signed artifact metadata/signature checks, signed
in-place update verification, source tag, accepted upload, saved draft and
review submission have not yet been recorded. Public 1.7.2 availability is not
confirmed. Development checks and their limits are in [validation](VALIDATION.md).
