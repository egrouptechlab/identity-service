# #3: Settle the decisions blocking participant feedback channels

**Status:** OPEN — decision brief, no code
**Issue:** https://github.com/egrouptechlab/creaw-merl-backend-service/issues/3
**Branch:** `feature/3-feedback-decisions`
**Type:** chore
**Pillars:** all

## Summary

Participant feedback over USSD (and later WhatsApp) is designed in
[`docs/participant-feedback-design.md`](../participant-feedback-design.md). Twenty-one decisions in its
§13 are still open, and several change what gets built. This brief lists them in the order they need
answering, with the options, a recommendation, who decides, and which build issue each one blocks.

The build issues are:
- **#4**: the feedback module and the portal queue (backend)
- **#5**: the private channel API (backend)
- **creaw-survivor-self-service#1**: the channels service with the USSD menu

**How to use this:** the owner of each decision records the answer in the design doc's §13 table
(and here, in the Answer column), then tells the blocked issue. #3 closes when every row is answered
or deliberately deferred.

## Who decides

| Role | Decisions |
|---|---|
| Project manager | D1, D2, D3, D7, D16, D20 |
| M&E lead | D5, D6, D9, D21 |
| Safeguarding lead | D4, D8, D10, D12, D15 (with the SRHR lead), and sign-off on D2, D16 |
| Data protection officer | D14, and sign-off on D8, D21 |
| Field team lead | D17 |
| Tech lead | D18, D19 |

## 1. Answer first: long lead time

| # | Decision | Options | Recommendation | Blocks | Answer |
|---|---|---|---|---|---|
| D1 | Which USSD gateway and short code, and who pays per session? | Africa's Talking or another Kenyan gateway; a shared code with a CREAW extension, or a dedicated code; caller pays, or zero-rated | Africa's Talking, shared code with a CREAW extension for the pilot, zero-rated so callers pay nothing. **Start now:** a code takes weeks to get from the networks | creaw-survivor-self-service#1 and the pilot | |

## 2. Answer before building #5 (the channel API)

| # | Decision | Options | Recommendation | Blocks | Answer |
|---|---|---|---|---|---|
| D2 | Caller checks. **Decided:** identify by phone, otherwise by ID number. Still open: the second check with an ID number, and the try limits | Year of birth; last 3 ID digits; a PIN set at enrolment. Limits per phone and per ID number | Year of birth with the ID number. 3 failed tries per phone and 5 per ID number in 24 hours. A PIN is strongest but needs a field-app change and resets | #5 | **Decided (PM, 2026-11-07):** no second check and no try limits; the ID number alone identifies a caller on another phone. The service is for making it easy for survivors to reach CREAW. Accepted risk recorded in the design §4 |
| D14 | Minimum age to be identified and linked to a record | 18; a lower age with consent rules; none | 18 until the data protection officer confirms what consent covers younger SRHR participants. Younger callers still get the anonymous flows | #5 | |
| D16 | Ask a registered phone for the year of birth before listing the person's own sessions and groups? | Yes (on by default); no | Yes. Phones are shared; without it, whoever holds the phone sees which groups the participant attends | #5 | **Decided (2026-11-07): no**, following D2 (no year-of-birth checks) |
| D17 | Accept the CREAW number (`C-…`) in place of an ID number? | Yes; no | Yes, if participants carry it on a card: it helps adolescents and anyone without an ID. Field team to confirm participants actually know it | #5 | |
| D19 | How the channels service proves who it is to the backend | API key on the private network; mutual TLS; short-lived signed tokens | API key on the private network for the pilot; move to mTLS or signed tokens if the services ever run on different networks | #5, creaw-survivor-self-service#1 | |

## 3. Answer before building #4 (the feedback module and queue)

| # | Decision | Options | Recommendation | Blocks | Answer |
|---|---|---|---|---|---|
| D3 | What can anonymous callers do (not registered, no ID, or chose to continue without)? | Problems, call-backs and facility ratings; nothing; everything | Problems, call-backs and facility ratings. Programme feedback and session ratings need an identified caller, because they list the person's own sessions | #4, #5, creaw-survivor-self-service#1 | |
| D5 | Who works the problem and call-back queue, and how fast must they respond? | One central M&E officer; one per pillar; pillar case officers | A named M&E officer per pillar, 3 working days. Needs a role holding the new feedback permissions | #4 (role matrix) | **Decided for now (PM, 2026-11-07):** anyone holding the feedback permissions can work the queue; the team assigns a dedicated role later. No response-time target yet |
| D6 | Are the questions fixed per release, or editable by staff? Can a rating be changed? | Fixed per release; editable in the portal. Latest rating wins; first rating stands | Fixed per release for the pilot; the latest rating wins | #4 | |
| D8 | Allow free-text comments? They can contain names and personal details | Yes, with a cap; no | Yes, optional: 120 characters on USSD, 500 on WhatsApp, kept out of logs and the audit payload | #4 | |

## 4. Safeguarding sign-off: answer before the menus are written

| # | Decision | Options | Recommendation | Blocks | Answer |
|---|---|---|---|---|---|
| D4 | Are VAWG participants included, and how? | Shared flows only (problems, call-backs, facility ratings); fully included; excluded | Shared flows only, never named anywhere on screen. Safeguarding lead signs off the exact wording | creaw-survivor-self-service#1 (wording); #5 | **Decided (2026-11-07):** fully included; counselling, mediation and court sessions and legal cases can be rated, under neutral labels. Safeguarding sign-off on wording still needed |
| D15 | SRHR wording: neutral labels for group types, and the extra problem and facility questions | As drafted in the design §4; reworded | SRHR lead and safeguarding lead sign off together with D4 | creaw-survivor-self-service#1 | |
| D10 | Show the national GBV helpline (1195) on the main menu? | Yes, to everyone; no | Yes, shown to everyone so it reveals nothing. **Confirm 1195 is still the right number** before launch (not verified in the design) | creaw-survivor-self-service#1 | |

## 5. Can wait until the build starts

| # | Decision | Options | Recommendation | Blocks | Answer |
|---|---|---|---|---|---|
| D7 | Languages | English and Kiswahili; more | English and Kiswahili | creaw-survivor-self-service#1 | |
| D9 | Which partner institutions count as "facilities" for rating? | All active; some types only | All active ones, grouped by county; M&E can exclude types (for example courts) in configuration | #5, creaw-survivor-self-service#1 | |
| D18 | Redis for the channels service | Its own instance; a separate database number with its own login on the backend's Redis | Its own instance if hosting allows; otherwise a separate database number with its own Redis user, so it can't read the backend's keys | creaw-survivor-self-service#1 | **Decided for now (PM, 2026-11-07):** the backend's Redis instance, kept apart by key prefix (`ch:`, `wa:`) |
| D20 | The new repo's name and owner | — | **Name decided (2026-11-07):** `egrouptechlab/creaw-survivor-self-service`. Owner still open: the same team and code style as the backend. Keep "survivor" out of anything outsiders see (public gateway hostname, gateway app name, WhatsApp display name) | creaw-survivor-self-service#1 | **Done (2026-11-07):** repo created |
| D21 | How long to keep channel session logs, and does the portal need channel figures (drop-off, volume)? | 6, 12 or 24 months; portal figures now or later | 12 months. Channel figures stay in the channels service's metrics for the pilot; add them to the portal only if M&E asks | creaw-survivor-self-service#1 | |

## 6. Deferred until the USSD pilot (WhatsApp)

| # | Decision | Recommendation | Answer |
|---|---|---|---|
| D11 | WhatsApp provider: Meta's Cloud API directly, or a reseller | If the USSD gateway also offers WhatsApp, compare it first: one contract and one bill | Deferred |
| D12 | WhatsApp number and display name ("CREAW" itself may be a signal on a shared phone) | A dedicated number; safeguarding lead chooses the display name | Deferred |
| D13 | Which flows use WhatsApp Flows forms instead of chat menus | Chat menus for all five first; move problem reports and facility ratings to forms if many people drop out | Deferred |

## What changes if a recommendation is rejected

| If… | Then |
|---|---|
| D3 allows anonymous programme feedback | Anonymous ratings can't be tied to a session, so per-session figures lose accuracy; #4's rules change |
| D4 includes VAWG fully | `pillars.vawg` needs a read service with neutral labels and its own safeguarding review; #5 grows |
| D6 makes questions editable | A new `feedback_question` table and portal screens in #4; the menus fetch questions from the backend |
| D14 lowers the age | Consent rules must be designed with the data protection officer before #5 |

## Answered so far

| Date | Decision | Answer |
|---|---|---|
| 2026-11-07 | D2 | Phone, or the ID number alone on another phone. No second check, no try limits |
| 2026-11-07 | D5 | Anyone with the feedback permissions works the queue for now; dedicated role later |
| 2026-11-07 | D16 | No year-of-birth check on registered phones (follows D2) |
| 2026-11-07 | D18 | The backend's Redis instance, separate key prefixes |
| 2026-11-07 | D20 | Repo `creaw-survivor-self-service` created |
| 2026-11-07 | D4 | VAWG fully included: its sessions and cases can be rated, under neutral labels |
| 2026-11-07 | Audit | The audit log stores everything; no redaction anywhere |

Note on D2: the field app is used only by MERL field officers, never by survivors, so no field-app
change follows from any identification decision.

## Open questions

- Who owns each remaining decision, and by when? The PM to assign names and dates to the role table above.
- D10: is 1195 still the national GBV helpline? Check before launch.

## Links

- Issue: https://github.com/egrouptechlab/creaw-merl-backend-service/issues/3
- Design: `docs/participant-feedback-design.md` §13 (decisions), §4 (caller safety)
- Build issues: #4, #5, egrouptechlab/creaw-survivor-self-service#1
