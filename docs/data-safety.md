# Google Play Data safety, line by line

What the Android app actually does, set against the Data safety form
(Play Console → Policy → App content → Data safety). The server's side is
the Proxy's `CONTRACT.md`, section **Data the service keeps and shares**
(PX12, 03.12.2026). The privacy page is the website's (`public/privacy.html`).
Where this page and the code disagree, the code is right and this page has a
bug. Codex audit AD10, 04.12.2026, Android at `main` after #481.

The form describes every variant distributed through Play: Internal, closed
testing (alpha) and production. `fast` and `debug` never reach Play.

## Step 1. Data collection and security

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes** | Everything below. |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | Every endpoint is HTTPS (Firebase, Proxy, catalogue art). The manifest sets no `usesCleartextTraffic` and no network security config, so with target SDK 37 cleartext is refused. |
| Account creation methods | **OAuth** (Sign in with Google) | `feature/account`. The guest id below is not an account the person creates. |
| Delete account URL | `https://tieryourlife.com/delete-account.html` | Also in the app: Settings → account → Delete account (`AccountApi.kt:8`, `DELETE /boards/account`). |
| Delete some data without deleting the account | **Yes**, `https://tieryourlife.com/delete-account.html#some-data` | A board, a published list, a ranking, the backup (turn off Back up my boards), a face. |

## Step 2. Data types

Mark these and nothing else. **Changed** is a change from the answers sent on
20.11.2026 (submission 14). **Check** is a question for Danylo: the facts are
below, and Google's definitions allow either answer.

| Category → type | Collected | Shared | Ephemeral | Required / Optional | Purposes | Status |
|---|---|---|---|---|---|---|
| Personal info → **Name** | Yes | **Check** (marked) | No | Optional | App functionality, Account management | As sent |
| Personal info → **Email address** | Yes | No | No | Optional | Account management, Fraud prevention, security, and compliance | **Changed**: add Fraud prevention (the hashed e-mail keeps a ban past erasure) |
| Personal info → **User IDs** | Yes | No | No | **Required** | App functionality, Account management, Analytics, Fraud prevention, security, and compliance | **Changed**: Optional → Required, add Analytics |
| Photos and videos → **Photos** | Yes | **Check** (marked) | No | Optional | App functionality | As sent |
| App activity → **App interactions** | Yes | No | No | Optional | App functionality, Analytics | As sent |
| App activity → **In-app search history** | Yes | No | No | Optional | App functionality, Analytics | As sent |
| App activity → **Other user-generated content** | Yes | **Check** (marked) | No | Optional | App functionality | As sent |
| App activity → **Other actions** | Yes | No | No | Optional | App functionality | **Changed**: new |
| Contacts → **Contacts** | **Check** | No | No | Optional | App functionality | **Check**: follows of authors |
| App info and performance → **Crash logs** | Yes | No | No | Required | Analytics | As sent |
| App info and performance → **Diagnostics** | Yes | No | No | Required | Analytics | As sent |
| Device or other IDs → **Device or other IDs** | Yes | No | No | Required | App functionality, Analytics, Fraud prevention, security, and compliance | As sent |

Not collected: Location (the region is the device's locale setting, never the
IP), Financial info, Health, Messages, Audio, Videos, Files and docs, Calendar,
Installed apps, Web browsing. No advertising ID: the app has no ads and no
`AD_ID` permission.

## Step 3. Each type, against the code

### User IDs: Required

A fresh install with no Google sign-in still gets a Firebase uid. The first
request to the Proxy that needs a token signs in anonymously
(`core/network/.../AppCheckModule.kt:27`,
`feature/account/data/.../FirebaseAccountRepository.kt:173`), and the
community catalogue is read at start. The uid then rides every Proxy request
as an ID token (`core/network/.../IdTokenInterceptor.kt`). It is also set on
Crashlytics (`core/logging/.../Logging.kt:25`), and the server keeps a hash
of it for a night to count each person once a day. A person cannot stop
this, so the answer is **Required**. A guest is deleted 30 days after its
last use (Proxy `sweepGuests`).

### Name, Email address, Photos (the face)

Only with Sign in with Google. Firebase Auth keeps all three. The Proxy never
writes the e-mail. It uses the e-mail for the owner check and moderator
search, and hashed, for a ban kept past erasure. That is why Fraud prevention
is a purpose. Name and face go on everything the person publishes.

### Photos, Other user-generated content

Own photographs on cards, covers and the face. Boards while Back up my boards
is on, and with them what the person wrote about a card (`TierItem.note`): it is
sent to their account only and is in no publish, link or shared picture. Published lists and rankings, reports, proposed sections and topics.
All of them are the person's choice: **Optional**.

### Other actions: new

Google puts likes and gameplay here. The app sends:
- likes of rankings (`CommunityApi.kt:166`, `PUT lists/{id}/rankings/{uid}/like`), kept until taken back;
- takes: a list opened to rank is counted;
- the games and placings of begun lists (Continue) for a signed-in account
  (`feature/community/data/.../sync/StartedListsSync.kt`), kept until removed.
  This sync does not depend on Back up my boards;
- a board's game, inside its backup.

All of them happen only when the person does them: **Optional**, App functionality.

### App interactions, In-app search history

App interactions are the usage statistics batch (`core/usage/.../UsageReporter.kt:59`):
sessions, first steps, feature counts, version, locale and crashed sessions.
Settings → Send usage statistics stops all of it, and it is never sent from
an install that did not come from Play. Follows of sections and topics and
rankings of other people's lists are also counted here.

Search history is the words of picture and list searches. The server keeps
them cleaned, with no uid, for 90 days, and so are searches that found
nothing. Searching is the person's choice: **Optional**.

The topic picker sends one word of the board's title when it opens, the
first word of three letters or more (`TopicPickerViewModel.kt:109`,
`topicLookupWord`). It goes to `GET /lists/topics?query=` to suggest a topic
the title names. The server does not count or keep it, apart from the
platform's request log. The privacy page says so (see "Texts" below).

### Crash logs, Diagnostics, Device or other IDs: Required

Crashlytics gets fatal crashes and also chosen non-fatal errors with their
breadcrumbs (`core/logging/.../CrashlyticsTree.kt:54`), with the uid. Send
usage statistics does not switch it off. Device or other IDs are the Firebase
installation id (Crashlytics) and App Check through Play Integrity. Crashlytics
data is exported to BigQuery. Its retention is set in the console, not in
code.

### Contacts: check

Google's Contacts includes "social graph information". Following an author
(`CommunityApi.kt:72`, `POST lists/follow/{authorUid}`) is kept server-side
as a follower → author link, and the author sees the count. The app never
reads the address book. Marking Contacts (Collected, Optional, App
functionality) is the cautious answer. Leaving it unmarked relies on reading
"contacts" as the device's contacts.

### Shared: check

Name, Photos and Other UGC are marked Shared today. Everything else goes to
processors working for us: Firebase/Google Cloud, Cloud Vision, Natural
Language and Gemini. Search words go to catalogues (TMDB, AniList, IGDB,
Steam, Open Library, iNaturalist, Wikidata, Wikimedia; Serper as a last
resort) from our server, at the person's request, with no uid or address.
Google does not count either as sharing. What other people see of a
published list is shown at the person's own direction, and Google allows
that not to count as sharing either. Keeping Shared marked over-discloses,
which is allowed. Unmarking it is also defensible. It is Danylo's choice.

### How long: check against the consoles

Retention set in code is in the Proxy contract. Several periods are set in
the consoles, not in code, and should be read there before an answer or a
page states them: Cloud Logging, Crashlytics and its BigQuery table,
Firestore backups and point-in-time recovery, and the Storage soft delete
(Proxy `CONTRACT.md`, "Not set in code").

## Texts in the app

- The privacy policy link is `SettingsScreen.kt:632`,
  `https://tieryourlife.com/privacy.html`, under Settings → Privacy policy.
  The app does not link `delete-account.html#some-data`: it deletes in place.
- Settings → Send usage statistics: "Anonymous counts of what is used,
  without your account". This agrees with the privacy page's Usage
  statistics: the requests carry the sign-in, but the totals keep nobody.
- The website's privacy page (Web owns it) matches the app since Web #340
  (main `e1351ef`, dated 4 December 2026):
  1. **Crash reports and diagnostics** covers errors the app recovers from as
     well as crashes, with recent log lines and the account's or guest's id,
     and says the usage statistics switch does not stop them.
  2. **The boards stay on your phone** names the one exception: Topic sends
     one word of the board's title, the first of three letters or more, to
     suggest a topic. It is not counted or kept, apart from the request log.
