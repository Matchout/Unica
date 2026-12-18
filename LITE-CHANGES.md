# Unica (unofficial; formerly UniCanta Lite)

Modified on 2026-12-17.

- Canta: https://github.com/samolego/Canta (commit bbebcda963ac0eb416ef37c89038612317f5c12f)
- UniCanta: https://github.com/303562915/unicanta (commit a508edc0abbb5fc9879a32830d55179ed8465751)
- UAD database: https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation
- Shizuku: https://github.com/RikkaApps/Shizuku-API

This derivative keeps the upstream Canta uninstall/reinstall interface and
imports compatible Chinese translations, translated package descriptions,
local ROM-specific risk rules, and a limited package-list permission port.
It does not import the UniCanta community, accounts, chat, telemetry or shop.
The Android app is built without INTERNET permission. Database updates are
obtained by reviewing the data inputs and rebuilding the APK. Local risk rules do not guarantee safety.
V6 introduces a HyperOS-inspired Compose UI (not the MIUIX library).
V7 adds contrast-aware system bars and rounded page transitions, including
predictive back gestures; navigation and uninstall safety logic are unchanged.
V8 consolidates UI design tokens, uses shared root navigation, removes whole-page
predictive-back fading, and improves empty states and selection indicators.
V8.2 scopes the settings icon-spacing patch to the ordinary settings row.
V8.3 makes the three root tabs peers, switches content immediately, and clips
app card press feedback to the common card shape. Secondary navigation remains.
V8.3.1 fixes the old pager removal anchor and preserves source-preparation logs.
V8.4 shortens FAB motion, reduces elevation, and keeps selection review
in a dialog instead of inserting a panel above the list.
V9 caches the offline database and device rules per process, renders only missing
icons with bounded concurrency, avoids sorting on each icon update, and checks
authorization, user, package state and risk before every confirmed batch.
Local critical rules and essential package protections cannot be overridden.
V9.1 removes layered navigation backgrounds, adds a small moving indicator,
uses a continuous lazy list and grouped settings, and reduces decorative badges.
It separates icon state by package, prioritizes visible icons, and refreshes
metadata in one snapshot while preserving the existing safety preflight.
V9.1.1 aligns inline risk labels, compacts the solid warning chip, and
replaces default row/menu and tab ripples with small draw-only feedback.
V9.1.2 renames the app to Unica, retains the existing package ID and original
launcher icon, and joins the highlights of adjacent selected list rows.
V9.2 adds bounded local ROM detection, conservative restrictive-rule matching,
current-user launcher/IME/dialer/SMS protection, unknown-system-package
protection by default, refresh ownership, cached icon lookup, localized
warning prefixes and a compact database. Original data inputs are archived
under third_party/uad-data; UAD-ng repository license is GPL-3.0.
V9.2.1 removes the duplicate Settings menu row and keeps the navigation
viewport full-size with the root bar inside the main destination. Secondary
pages use opaque, matching slide transitions without predictive shrink.
V9.2.2 falls back conservatively on incomplete local device properties,
retries incomplete profiles, preserves per-package role checks, reports
batch interruption reasons, commits badges together, avoids icon indexing
in preflight, and improves empty-list refresh, filtering, text overflow,
selection state and permission refresh without adding features.
V9.2.3 caches static data separately from device policy, verifies role candidates
through the current-user Shizuku package service, isolates role/risk failures
from icon loading, coalesces pending refreshes and explains disabled selection.
V9.2.4 holds the pull-to-refresh indicator independently of actual loading
and safety readiness, avoiding a short reversed animation on cached refresh.
The version is marked -lite.9.2.4 and the upstream attribution is retained.
The release variant uses the upstream R8 and resource shrinking rules.
CI supports optional private signing secrets; the Release APK is re-signed
after Gradle runs. If none of the four secrets are set, a temporary test
signature is allowed only when fixed signing was not required. Partial
configuration fails. No key is archived.
The underlying source and data copyrights and licenses remain applicable.
Original source and data licenses remain applicable; see the LICENSE files.
