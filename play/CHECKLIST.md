# Play Submission Checklist — Daily Discipline V1

Status: **pre-submission checklist.** Nothing here has been submitted to Google Play. Work through each item in order; do not claim the app is published or approved until Google Play has actually approved it.

## 1. Developer account (user)

- [ ] Create a Google Play developer account at https://play.google.com/console — a personal account costs a one-time **$25** fee (payable to Google; the fee and account type are Google's current terms — confirm them on the Console page at signup).
- [ ] Decide the **developer name** shown publicly on Play. This is a legal/public identity decision — it cannot stay a placeholder at submission. Once decided, replace `[Developer Name]` in PRIVACY.md, TERMS.md, and DATA_SAFETY.md, and use the same name in the Console.
- [ ] Decide the **support email** shown publicly on Play and in the privacy policy / terms. Replace `[support email]` in PRIVACY.md and TERMS.md. It should be an address the user actually monitors (e.g. the Gmail already connected for this project — confirm which address before using it).
- [ ] Decide the **effective date** for the privacy policy and terms (normally the publication date). Replace `[Effective Date]` in PRIVACY.md and TERMS.md.
- [ ] Read PRIVACY.md, TERMS.md, STORE_LISTING.md, and DATA_SAFETY.md in full and approve the wording. If any described behaviour does not match the app on the user's phone, fix the app or the text first — do not submit a description the app does not match.
- [ ] Publish the privacy policy somewhere public (a hosted URL is required by Play) and put that URL in the Console. The policy text lives in this folder as PRIVACY.md; hosting it (for example as a page on the user's portfolio site or a public document link) is a separate step still to do.

## 2. Release build (release-build work)

- [ ] Create the **release keystore** and keep it backed up in a safe place. Losing it means the app can never be updated under the same signing identity. Follow `RELEASE.md` in the project root (`~/workspace/projects/daily-discipline/RELEASE.md`) for the exact steps. **Note:** RELEASE.md is being written in parallel by the release-build work; if it does not exist yet when this checklist is read, it is still in progress — do not invent keystore steps, wait for that document.
- [ ] Produce the **signed Android App Bundle (AAB)** for release, following RELEASE.md. Confirm the version is 1.0 and the package is `com.daily.discipline`.
- [ ] Install the release build on the real phone and do a final pass: open every screen, complete a task, run the stopwatch, export and re-import a backup (both plain and password-protected), and confirm no placeholder text or fake button remains.

## 3. Store assets (user — real device)

- [ ] **Screenshots — capture on the real phone** (the user's Android phone, not an emulator, not mockups). Capture each of these screens, in the app's normal light theme unless a dark shot is also wanted:
  1. Home (dashboard)
  2. Today (task list, with some tasks)
  3. Time (stopwatch / time tracking)
  4. Insights (statistics)
  5. History
  6. Settings
  7. Welcome tour (one or two slides — capture the first slide and the final "Ready to begin?" slide)
- [ ] Check the screenshots: no personal or sensitive information visible in task titles, no placeholder text, text legible at Play's display sizes.
- [ ] **Feature graphic, 1024 × 500 px** — create it (app name + tagline "Small steps. Every day." + simple visual). Still to be done.
- [ ] **App icon confirmation** — confirm the final launcher/adaptive icon in the release build is the icon to publish, and that it matches the feature graphic and screenshots.

## 4. Play Console listing (user)

- [ ] Enter the store listing from STORE_LISTING.md: app name, short description (≤ 80 characters), full description, category (Productivity).
- [ ] Complete the **content rating questionnaire** (expect Everyone; see STORE_LISTING.md notes).
- [ ] Complete the **Data Safety form** using DATA_SAFETY.md. Re-verify every answer against the final release build before submitting.
- [ ] Upload the privacy policy URL (see item 1).
- [ ] Set the target audience / content rating, and confirm no ads and no in-app purchases are declared for V1.

## 5. Testing track before production

- [ ] Upload the signed AAB to an **internal testing** track first and install it from Play on the real phone.
- [ ] Confirm the Play-installed build behaves the same as the locally installed release build (tasks, reminders, backup export/import).
- [ ] Only then promote to production. Do not skip the testing track to save time.

## 6. After submission

- [ ] Wait for Google's review. Do not tell anyone the app is "on Play" until the production release shows as approved/published in the Console.
- [ ] Note the approval date and the published store URL here once it exists: [store URL — fill in after approval].

## Deliberately NOT in V1 — do not promise these in the listing

Premium features, advertising, and Discipline Credits (DC) are not in version 1.0. Do not mention them in the store listing, privacy policy, or terms, and do not add them to the Data Safety form.
