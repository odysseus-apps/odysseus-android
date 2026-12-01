# Glossary

Mythic words appear **only** in UI strings. Code, data and logs use the code term.

| UI (EN) | Code term | Meaning |
|---|---|---|
| The Watch / on watch | `ScreenMonitor` | AccessibilityService host + event routing |
| Sirens | `DetectionCategory` | `EXPLICIT` (always on), `REVEALING`, `BORDERLINE`, `TEST` |
| Steer clear | `Intervention` | Anything enforcement shows the user |
| Warning n of N | `Strike` | One counted finding, one app, one day |
| App anchored | `AppSuspension` | App unusable until its countdown ends |
| The Chart | `WebFilter` | URL rules, keyword lists, Private DNS |
| Off the chart | `Finding.Web` | URL-rule or keyword hit |
| Out of sight | `Finding.PrivateBrowsing` | Incognito / private tab |
| Fog | `Finding.Unobservable` | Screenshot refused (FLAG_SECURE) |
| The Mast | `TamperProtection` | Guards for exactly four actions: uninstall, deactivate admin, stop accessibility, change Private DNS |
| Rope pull | `TamperAttempt` | A guard rule fired |
| The Rope | `Commitment.partnerPin` | Partner PIN, set once, reused for every tie; changed only with the old one |
| Tie / bound | `CommitmentState.Locked(session)` | Session timer chosen at tie runs at once; relaxing refused, guards on |
| Session length | `SessionLength` | 15 min – 30 days, chosen each time the user ties |
| Untied | `CommitmentState.Unlocked` | Session ended or partner PIN entered; free until the next tie |
| Harbor | `Support` | Quotes, breathing, journal launcher |
| Never scan | `AppMode.EXEMPT` | Skipped by every detector |
| Journal app | `AppRules.journal` | Exempt + never suspended + badge |
| Days at sea / calm days | `protectedDays` / `cleanDays` | Days protected / days with zero findings |
| Tighten / loosen | `ChangeClass.TIGHTEN` / `RELAX` | Policy change direction |
- **Site list** — a shipped public list of whole websites (adult, gambling, social media) matched by domain including subdomains; stored as a `DomainSet` of 64-bit hashes.
