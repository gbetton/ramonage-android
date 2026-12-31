# Ramonage Android

Native Android app for chimney sweeping, the mobile client of the [Ramonage web app](https://github.com/gbetton/ramonage-web):
it calls the REST API of its back end.

An administrator signs in with their Google account, then finds, adds and changes the customers, calls them and gets
directions to them: see the [user guide](#user-guide). The following features come with the
[issues](https://github.com/gbetton/ramonage-android/issues).

## User guide

The main features, with screenshots of made-up customers.

### Signing in

Open the app and tap **Se connecter avec Google**, then choose the Google account of an administrator. An account
that is not an administrator of the instance is refused. The badge under the name says which instance the app is
connected to (test or production).

<img src="docs/images/sign-in.png" alt="Sign-in screen with the Google button" width="270">

### Customers

The **Clients** tab lists the customers by last name, with their address and their appliances, ten at a time: the next
ones load as you scroll to the bottom of the list. The app opens on it for the administrator last signed in. When
nobody has used the app for a while, the server takes a few seconds to wake up: grey cards wait for the customers. The
badge shows how many customers there are. The search field searches the customers once you pause typing, by first name,
last name, phone, e-mail or address, ignoring case and accents; the badge then shows how many customers match. Pull the
list down to load it again.

The round button on the right of each customer opens the phone's dialer with its number, ready to call: the call
itself is yours to start. It is greyed out for a customer without a phone number.

| List | Search |
| --- | --- |
| <img src="docs/images/customers.png" alt="List of customers with their call buttons" width="270"> | <img src="docs/images/customers-search.png" alt="List filtered by the search annecy" width="270"> |

### Customer details

Tap a customer to see its details: contact details, installation and notes. **Appeler** opens the dialer with its
number, **Itinéraire** opens Google Maps with the directions to its address, and **Rendez-vous** opens the form of a
new appointment for this customer, today. The last card, **Rendez-vous**, gives its next appointment, empty when
there is none: tap it to open its form and change it. Below, its last appointment and **Historique des rendez-vous**,
which opens its appointment history, show only when it has a past appointment. **Modifier**, at the bottom, opens its
form.

The history shows the customer's appointments on a timeline grouped by year, the most recent first, as on the web:
each with its day and its times, *à venir* and an orange dot when it is still to come, and its notes below. Pull it
down to load it again; it is also loaded again each time it is opened.

| Details | Appointment history |
| --- | --- |
| <img src="docs/images/customer-details.png" alt="Details of a customer with Appeler, Itinéraire, Rendez-vous, its next and last appointments and Modifier" width="270"> | <img src="docs/images/customer-history.png" alt="Appointment history of a customer on a timeline grouped by year" width="270"> |

### Adding and changing a customer

**+**, at the top of the list, opens the form of a new customer; **Modifier** opens the form of the customer shown,
filled in. Last name, phone and address are required; the inserts and the heating systems are optional, such as for a
customer who only wants roof cleaning. The phone gets its spaces as you type it, and from 3 characters, addresses are
suggested. Each error shows under its field; a save that fails keeps what you typed. **Enregistrer** saves the
customer: a change is confirmed on its details by "Modifications enregistrées". Closing the form after a change, with
✕ or the back gesture, asks first.

| New customer, saved empty | Changing a customer |
| --- | --- |
| <img src="docs/images/customer-new.png" alt="Form of a new customer showing the required fields" width="270"> | <img src="docs/images/customer-edit.png" alt="Form of a customer filled in" width="270"> |

### Appointments

The **Rendez-vous** tab shows today's agenda, as the web app's agenda does: the working hours from top to bottom,
each appointment as an orange block as tall as it lasts, with its time slot, the customer's name and, under it, the
town, and each free half hour in green. After the town comes the road to the next appointment of the day, by car, such
as **6,4 km ↓**, or **9 min ↓** when the planning settings of the web app show driving times; there is none after the
last appointment, nor when the road is not known. The break between the morning and the afternoon is gray, and so is an absence, with its
text: its half hours are not free. Swipe left for the next day and right for the day before;
**Aujourd'hui** comes back to today. The orange **+** opens the form of a new appointment on the day shown;
tapping a free half hour opens it with that half hour as its start and end. Each day is loaded again each time it is
shown.

The three icons of each appointment call its customer (the dialer opens with the number, greyed out without
one), open the customer's details, in the Rendez-vous tab, and open Google Maps with the directions to the address.

The round button left of the **+** opens the route of the day shown in Google Maps, by car, for you to check before
leaving: from your departure address, to the customer of each appointment in the order of their times, and back. The
departure address is the one set on the web, in *Administrateurs, Tournée*. When the route cannot open (no appointment
that day, no departure address, more than 9 appointments, which Google Maps cannot take), a dialog tells why, and
nothing opens.

<img src="docs/images/appointments.png" alt="Today's agenda with the route button, appointments, free half hours, the break and an absence" width="270">

Tapping an appointment elsewhere than on its icons opens **Modifier le rendez-vous**, on the whole screen, as the
web app's form: the customer, which does not change, **Prestations \***, what the appointment is for (**Ramonage**,
**Nettoyage de toit** or both, at least one), then **Proche jusqu'à**, from 10 to 60 km (or minutes, when the
planning settings of the web app show driving times). **Prochains créneaux** suggests, as the web does, the earliest
free half hour from now on, in orange, and the earliest near another appointment within that limit, in green, over
the next 3 months, out of the absences, the public holidays and the appointment's own slot: tapping one sets its day, its start and its
end; nothing is saved. Until it is known, or without a slot, it says so in gray: *Recherche…*,
*Choisissez d'abord un client*, *Aucun créneau libre d'ici le…*. The calendar of the month has two bars under each day to come,
for its morning and its afternoon: green when a free slot is near another appointment, within that limit, or when
the half-day is empty; orange when its free slots are all far; a day with a near slot is circled in green, a full day
in gray. Sundays cannot be chosen. Under it, the day chosen is drawn as in the agenda, with the time of each half hour on the
left: its free half hours, green when near and pale orange when far, its appointments with the road to the next one
after the town, as in the agenda, and its absences hatched in gray, which can still be chosen. An
appointment just before or after a free half hour also shows the road to the customer chosen, in a white pill on its
right, such as **14 km →**. Tapping a free half hour sets the start; **Début** and **Fin** can also be chosen in their menus, and the end
follows the start and the services, after the time they take, set on the web, until another one is chosen
in **Fin**. **Enregistrer** saves the change; a slot taken by another
appointment is refused. **Supprimer** deletes the appointment after a confirmation. The agenda is then loaded again
and confirms what was done. Closing the form after a change asks for a confirmation.

| Calendar and day | Times and notes |
| --- | --- |
| <img src="docs/images/appointment-edit.png" alt="Form of an appointment with its services, the nearness, the next slots, the calendar of the month and the day's slots" width="270"> | <img src="docs/images/appointment-edit-times.png" alt="Day's slots with a far slot and an absence, the start, the end and the notes" width="270"> |

**Nouveau rendez-vous** is the same form, without **Supprimer**. From the agenda, **Client \*** searches the customer
once the typing pauses, by name, phone, e-mail or address, and suggests the first 10 found just below; ✕ clears the customer chosen
to search another one. From a customer's details, the customer is already chosen. **Ramonage** is chosen at first, as on
the web. The near and far slots show once
the customer is chosen. The start and the end are empty until chosen, unless a free half hour of the agenda
was tapped. **Créer le rendez-vous** tells what is missing, adds the appointment, then the agenda shows it and
confirms it.

<img src="docs/images/appointment-new.png" alt="Form of a new appointment with the customers found for ann and its services" width="270">

### Appointment requests

The **Demandes** tab lists the appointments that customers ask for in their space of the public site, the oldest request
first, as on the web: the customer, with the phone number and the address, the services wanted in orange, their message
if any, one to three slots in order of preference, and when the request was sent. The number and the round button with a
phone both open the phone's dialer. The first slot still free is chosen, in orange; tapping another one chooses it. A
slot that another appointment has taken since says **Déjà pris**, and one that has gone by **Passé**: neither can be
chosen any more.

**Voir dans le calendrier** opens the day of the slot chosen, drawn as in the agenda: the slot is filled in orange among
the appointments of the day, with the road from the one before and to the one after. The other slots of the request are
at the top: tapping one shows its day.

**Valider**, on the card and at the bottom of the day, accepts the slot chosen, without a confirmation: the appointment
is created with the customer, the services and the message as notes, and the request leaves the list. A green box above
the requests says so, and its **Voir le rendez-vous** opens the appointment. **Refuser** closes the request without an
appointment, even when none of its slots is free any more; the confirmation offers to call the customer first, to find
another slot. Either way, the back end sends an email to the customer, as from the web.

The number after the title is the one of the requests that wait, and so is the orange badge on the tab, which shows
whichever tab is open. Both are up to date each time the app is opened or comes back to the screen, and each time the
list is shown; pull it down to load it again.

<img src="docs/images/appointment-requests.png" alt="List of appointment requests with their customers, a message, and the slots asked for, one of them already taken, with the buttons to answer" width="270">
<img src="docs/images/appointment-request-day.png" alt="Day of an appointment request: the slot asked for, filled in orange, between two appointments, with the roads, and the buttons to answer" width="270">

### Callback requests

The **Rappels** tab lists the visitors of the public site who asked to be called back and are still to handle, the
oldest request first, as on the web: the name, the phone number, the town, the services wanted in orange, the insert
types when given, and when the request was sent. The number and the round button with a phone both open the phone's
dialer, ready to call. The number after the title is the one of the requests to handle, and so is the orange badge on
the tab, which shows whichever tab is open. Both are up to date each time the app is opened or comes back to the
screen, and each time the list is shown; pull it down to load it again. As for the customers, the next requests load
as you scroll down, while the number counts all of them.

The round button with a check marks a request as handled, without a confirmation, and so does swiping its card to the
left: the request leaves the list, as on the web.

<img src="docs/images/callback-requests.png" alt="List of callback requests with their numbers, call buttons and check buttons" width="270">
<img src="docs/images/callback-request-swipe.png" alt="Card of a callback request swiped to the left, which shows Traitée" width="270">

### Notifications

While an administrator is signed in, the phone shows a notification as soon as a customer asks for an appointment
(**Nouvelle demande de RDV**) or someone asks to be called back (**Nouvelle demande de rappel**), even when the app is
closed. It says nothing about the customer, as a locked phone shows it too. Tapping it opens the list of these requests;
a form being filled in stays behind, with the back gesture. A second request of the same kind replaces the notification
of the first one. From Android 13 on, the app asks for the permission once, after the first sign-in.

### Settings

The **Réglages** tab shows the account signed in and the version of the app. When a newer version is published,
it is written below, and **Mettre à jour** downloads it, then Android asks to confirm its installation; the first
time, Android also asks to allow the app to install others. **Se déconnecter** ends the session.

**Demandes de rendez-vous** and **Demandes de rappel** say whether the [notifications](#notifications) of each kind are
on, and open the settings of Android that turn them on or off.

**Thème sombre** switches between the dark theme, the one at first, and a light one. Each account keeps its own choice on
the phone, even after signing out. The sign-in screen is always dark, and the screens of the car follow the car.

<img src="docs/images/settings.png" alt="Réglages tab with the account, the version, the notifications and the dark theme switch" width="270">
<img src="docs/images/appointments-light.png" alt="Rendez-vous tab in the light theme" width="270">

### In the car, with Android Auto

Ramonage also shows on the screen of a car connected with Android Auto, for the administrator signed in on the phone;
without one, it asks to sign in on the phone.

It opens on today's appointments, beside the map. The list holds the whole day: each appointment with its time, the
customer, the town and the road to the next one, the free time in green, each run of it on one line with its duration,
the break, and the absences with their reason. Each number of the list is the number of the same customer on the map,
where the road of the day, from the departure address and back, is in orange; a customer whose address is not located
has a gray number and no marker. The arrow of each appointment opens the navigation app of the car with the directions
to its customer. The orange arrow button opens the route of the whole day in Google Maps on the phone, only when parked,
as Android Auto takes one destination at a time. The map can be moved and zoomed; the target shows where the car is, as
a blue dot, after asking for the permission on the phone the first time, and the position itself is not sent; the
pictures of the map around it, asked from the back end, still tell roughly where the car is. The arrows show the
previous and next days, and the calendar, on the map, comes back to today. When the car cannot list the whole day, the
last line opens the rest of it.

Tapping an appointment opens its details: the date, the times and the duration, the customer's phone number and address,
the installation, and the notes of the appointment, which the car may cut. *Itinéraire* and *Appeler* work as in the
customer's details, which the icon at the top opens.

The button beside it opens the customers, in the order of the phone: name, address, appliances in orange, and a button
that opens the dialer of the car. The search field above finds the others as on the phone, by voice while driving, with
the keyboard when parked. The car limits the number of lines: the last one then tells how many other customers there
are.

Tapping a customer opens their details: contact details, installation, next and last appointments, and notes, which the
car may cut. *Itinéraire* opens the navigation app of the car and *Appeler* its dialer. The calendar at the top opens
the appointment history, by year, the most recent first; when the car cannot list them all, the last line tells how many
older ones there are.

An appointment is added without typing: tapping a free time of the day opens a new one there, the **+** at the top of a
customer's details opens one for that customer, today, and the pencil at the top of an appointment's details changes it.
The form lists the customer, the duration, an hour unless another one is chosen, the two next slots, the earliest in
orange and the earliest near another appointment in green, then the day and the times, from the start to the end. The
two slots are free for the whole duration: the button of each, in its color, sets the day and the start at once. Each
other line opens a list to choose from. The customer is found with the search of the customers, by voice while driving.
The days are the next ones but Sundays, with their free time, in green when a slot is near another appointment and in
orange when all are far. The times open the whole day as on the phone, to choose the start: its free half hours, in
green or orange by the same rule, between the appointments, each with the road to the customer chosen. The form then
keeps the roads to the appointments before and after the start. A start with less free time shortens the duration;
choosing a longer one then asks for another start. The check at the top saves the appointment, once a customer and a
start are chosen, and the bin deletes it, after asking. A short message then tells what was done. The notes are typed on
the phone and kept as they are.

## Technical decisions

The code is mostly written with an AI assistant and little reviewed by hand, so the stack favors strict typing and
compile-time checks, as in ramonage-web. Each decision is recorded here, with its reason, in the pull request that
introduces it. For any decision not recorded here, propose options with their trade-offs and wait for a choice.

| Topic | Decision | Reason |
| --- | --- | --- |
| Language and UI | Kotlin with Jetpack Compose (Material 3) | Same language as the back end; the current Android UI toolkit |
| Build | Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`) and the committed Gradle Wrapper; Android Gradle Plugin with its built-in Kotlin | Same build as ramonage-web; one place for dependency versions |
| Android versions | `minSdk` 29 (Android 10), compiled against and targeting API 37.2 (Android 17) | Covers nearly every phone in use; the latest AndroidX libraries require API 37.2 |
| API client | Generated by openapi-generator (`kotlin`, `jvm-retrofit2`, kotlinx.serialization) from `api/openapi.yaml` of ramonage-web, downloaded at the commit set by `ramonage.api.commit` in `gradle.properties` | Contract-first, as the web app: a gap between the app and the API fails the build; nothing to copy or keep in sync by hand |
| HTTP | Retrofit and OkHttp, with kotlinx.serialization | The most common Android HTTP stack; JSON checked against the generated models |
| Architecture | By feature: a screen (Compose), its `ViewModel` exposing a `StateFlow` of UI states, a repository calling the API off the main thread | The usual Android architecture, small enough for one module |
| Paging | Paging 3 (`androidx.paging`, `paging-compose`): a `PagingSource` of the pages of the back end, shown by `LazyPagingItems` | The standard Android library for lists loaded as they scroll: the next page, its loading and its errors with *Réessayer*, the position kept on a reload |
| Navigation | Navigation 3 (`androidx.navigation3`): the back stack is a list of `@Serializable` routes (`feature/home/HomeScreen.kt`), shown by `NavDisplay` under a fixed bottom bar | The navigation library made for Compose: a plain list, easy to test, kept across process death |
| Dependency injection | By hand: `AppContainer`, created by `RamonageApplication`, gives the repositories to the `ViewModel` factories | No library to learn for a small app; Hilt can replace it if it grows |
| Back end URL | Per build type, from the `ramonage.backendUrl.<buildType>` setting (`local.properties`, `-P` or `~/.gradle/gradle.properties`), into `BuildConfig.BACKEND_URL`; debug builds default to `http://localhost:8080/`, forwarded to the computer by `adb reverse`; the `staging` build type, a debug build named "Ramonage test", defaults to the test instance (`https://ramonage-betton-test.web.app/`) | Configured without changing code; no local address committed; the same setup for the emulator and a USB device, without the local network permission of Android 17; the local and test apps installed side by side, each named after its instance; a release build must name its back end |
| Sign-in | Credential Manager's "Sign in with Google" (`androidx.credentials`, `googleid`) gives a Google ID token, addressed to the back end's OAuth client (`ramonage.googleClientId.local` for "Ramonage local", `ramonage.googleClientId.staging` for "Ramonage test", as `serverClientId`); `POST /api/sign-in/google` checks it and opens the same session as the web sign-in | The account picker of the device; the back end applies the rules of the web sign-in; no password or token kept by the app |
| Signing in again | Google's `AuthorizationClient` (`play-services-auth`) gives a one-time server code of the administrator last signed in; `POST /api/sign-in/google/code` exchanges it and opens a new session | Nothing to show or tap, unlike Credential Manager, which cannot be given an account; no long-lived token kept by the app |
| Session | The back end's cookies (session and `XSRF-TOKEN`), kept by an OkHttp `CookieJar`, and the administrator last signed in, each encrypted with AES-GCM under a key of the Android Keystore, in a file of `noBackupFilesDir`; the `XSRF-TOKEN` sent back in `X-XSRF-TOKEN` | The administrator stays signed in across launches; the key never leaves the device; no library, as the back end encrypts with the JDK's AES/GCM |
| Notifications | Firebase Cloud Messaging (`firebase-messaging`), the phone being known by its Firebase installation ID; messages with data only, whose notification the app writes | Comes at once, even when the app is closed, at no cost; Google has deprecated the registration tokens; the text changes with the app |
| Firebase configuration | The `ramonage.firebase.*` settings of each app, made into the resources that Firebase reads at start by `app/build.gradle.kts`, without the `google-services` plugin nor its `google-services.json` | Set like the OAuth clients; no file per build type; an app without them builds and works, without notifications |
| Theme | The "Suie et braise" style of ramonage-web (its design tokens in `core/ui/theme/Color.kt`), dark like its sign-in screen or light like its pages; the screens use colors named by role (`RamonageTheme.colors`), never a token of one theme; its fonts, Space Grotesk and Inter, bundled in `res/font` | The same look as the web app, without any request to Google Fonts |
| Theme choice | On the phone, by administrator, in an encrypted file of `noBackupFilesDir` like the session (`feature/settings/ThemeRepository.kt`) | Known at launch, even offline, without a change of the API; the file names the accounts, hence the encryption; the choice does not follow the account to another phone |
| Test app version | The version of the app, then the number of commits of `main`: `0.1.0.57`; the same number as version code | Grows with each commit, without a file to change; the version of the production releases is left alone |
| App updates | The APKs of the GitHub releases, read from the GitHub API without an account: the latest release for production, the single pre-release `test`, replaced by CI after each merge into `main`, for "Ramonage test"; installed by Android's `PackageInstaller` | No store and no server to run; the release of the test app keeps one APK only |
| Test app signature | A key of its own, in the secrets of GitHub Actions | Android only updates an app with the same key; the debug key of a computer stays there |
| Android Auto | Google's Car App Library (`androidx.car.app`), in the same app, in the point of interest category; Car API level 7 at least | The only library for such screens; one app shares its session and its repositories between the phone and the car; the category closest to the app |
| Formatting | ktlint through Spotless | Same as ramonage-web |
| Static analysis | detekt and Android Lint, warnings as errors | Catches code smells and Android mistakes early |
| Tests | JUnit 4, MockK, kotlinx-coroutines-test, OkHttp MockWebServer, `paging-testing`; Compose UI tests run on the JVM with Robolectric, each class with `MainLooperFlush` around its compose rule (`testing/MainLooperFlush.kt`) | Robolectric needs no emulator: the UI tests run with `./gradlew test`, locally and in CI |
| User guide screenshots | [Roborazzi](https://github.com/takahirom/roborazzi), on the Robolectric UI tests (`userguide/UserGuideScreenshots.kt`), at the size of a Pixel 7 | The real screens with made-up customers, without an emulator or a Google sign-in, and always at the same size |
| Test coverage | Kover; the build fails below 80 % of the lines, generated code excluded | Same rule as ramonage-web |
| User-facing strings | `res/values/strings.xml`, in French | No hard-coded text; translatable |
| Dependency updates | Dependabot (Gradle, GitHub Actions), weekly, grouped | Built into GitHub |
| Secret detection | Gitleaks, run from its Docker image over the whole Git history and the staged changes | Same check as ramonage-web, locally and in CI |

Details:

- **API client:** `./gradlew :app:openApiGenerate` downloads the contract to `app/build/openapi/` and writes the
  interfaces and models to `app/build/generated/openapi/` (package `com.gbetton.ramonage.api`), never committed.
  The HTTP client itself is built by the app in `core/network/ApiClient.kt`. To follow a new version of the API,
  change `ramonage.api.commit` to a commit of ramonage-web's `main`.
- **Errors:** every call goes through `apiCall` (`core/network/ApiResult.kt`), which turns the response into an
  `ApiResult`: the value, or an `ApiError` (`Network`, `Http` with its status code, `InvalidResponse`). Each screen
  shows its own message for each error; no response body is shown or logged, as it could hold personal data.
- **Waking server:** the test server sleeps when nobody uses it, and its first answer then takes 10 to 20 seconds. The
  app waits for an answer up to 60 seconds, as Firebase Hosting does in front of it, but gives up connecting after 10:
  without network, it says so at once.
- **Threads:** repositories switch to `Dispatchers.IO` (injected, so tests replace it) and `ViewModel`s start the
  calls in `viewModelScope`; each screen state has an explicit loading, success and failure case.
- **Sign-in:** at start, the app opens at once for the administrator last signed in, kept by `LastAdmin`; the back end
  keeps its session for 30 minutes without requests, then the app opens a new one by itself (below). Only the sign-in
  asks `GET /api/instance` (the badge). The CSRF token belongs to the session, so `POST /api/sign-in/google` always
  follows a new `GET /api/instance`, which gives the token of the session the back end knows now: a token kept may
  belong to a session it has forgotten, and would be refused with 403. "Se déconnecter" (*Réglages* tab) calls
  `POST /api/logout` and forgets the cookies and the administrator even when the back end cannot be reached.
  `CredentialManagerGoogleAccounts` and `KeystoreCookieCipher` call system services that do not exist on the JVM: they
  are left out of the coverage, and the tests replace them through their interfaces.
- **Messages of the server:** `POST /api/phones` gives the back end the Firebase installation ID of the phone, each time
  Firebase registers it (`onRegistered`): `PhoneRepository` asks for it at each launch and each sign-in, and never while
  nobody is signed in, as `firebase_messaging_auto_init_enabled` is off. "Se déconnecter" sends it to
  `POST /api/phones/removal` while the session is open, then ends the registration, as a lost session does. A message
  only has a `kind` (`RequestKind`); `PhoneMessagingService` ignores one it does not know, or that comes once signed out.
  `RequestNotifications` shows a single notification by kind, as the back end may send a message twice, in a channel
  of its own.
- **Lost session:** without a session, the back end answers 401 to a reading and 403 to a change.
  `SessionRenewalInterceptor` then asks Google for a one-time server code of the administrator last signed in, without
  showing anything, has `POST /api/sign-in/google/code` open a new session with it, and sends the request again: the
  screens and what was typed stay. The requests that lose the session together wait for a single renewal. When Google
  or the back end cannot be reached, the request fails like any network error; only when one of them refuses (account
  removed from the device, access withdrawn, no longer an administrator) does the app go back to the sign-in.
  `AuthorizationServerCodes` calls Google Play services: it is left out of the coverage too.
- **Customers:** `GET /api/customers/page?page=&search=` gives the customers 10 at a time, with how many there are; the
  list asks for the next page when it is 3 customers from its end, through Paging 3
  (`feature/customers/CustomerPagingSource.kt`, `CustomersViewModel.kt`). The details, and the screens they open (form,
  history, new appointment), read their customer alone with `GET /api/customers/{id}`
  (`feature/customers/CustomerViewModel.kt`): a customer the back end no longer has (404) closes them. The list, from
  the page shown, and the customer shown are loaded again when the app comes back to the foreground and when they are
  pulled down; an answer 401 that remains after the renewal of the session takes the app back to the sign-in. "Se
  déconnecter" is in the *Réglages* tab.
- **Customer of a new appointment:** `GET /api/customers/page?page=1&search=` gives the first 10 customers that the
  back end finds, 300 ms after the last letter typed, as on the web
  (`feature/appointments/CustomerSuggestionsViewModel.kt`).
- **Services of an appointment:** `GET /api/service-durations` gives how long each service takes, read each time the form
  opens: the end proposed comes after their sum, or an hour after the start when it cannot be read. The end chosen
  is always the one saved. The car keeps its own duration, an hour at first.
- **Callback requests:** `GET /api/callback-requests/page` gives 10 requests at a time, those to handle first, the
  oldest first, then the handled ones, and how many are to handle; `feature/callback/` shows the first ones in that
  order, loads the next page when the list is 3 requests from its end, and only tells from the handled ones whether
  there are any. As a request handled moves the next pages, the page to load is found from the number of requests
  shown, and all are loaded again from the first one when that number changed elsewhere.
  `PATCH /api/callback-requests/{id}` marks one as handled; its card stays until the back end agrees.
  They are loaded each time the app comes back to the foreground, for the badge of their tab, and each time they show;
  after a load that failed, the badge hides, as on the web.
- **Appointment requests:** `GET /api/appointment-requests` gives every request that waits, the oldest first, and tells
  whether each slot is still free; `feature/request/` shows them in that order, and counts them for the badge of their
  tab. They are loaded when the callback requests are, and their badge hides after a load that failed too. The slot
  chosen in a request stays on the phone. Its day is the one of the agenda (`AppointmentsViewModel`), with the slot added
  among the appointments; `GET /api/customers/{id}/distances` gives the road from the customer visited before and to the
  one visited after (`RequestRoadsViewModel.kt`). `POST /api/appointment-requests/{id}/acceptance` accepts a slot, from its
  start, and `POST /api/appointment-requests/{id}/refusal` refuses the request; the back end changes nothing when the slot
  was taken or the request answered meanwhile (409, with a code that says which). After an answer the requests are loaded
  again, except when the back end could not be reached.
- **Search:** the search field of the list is sent to the back end 300 ms after the last letter typed, at once when
  cleared, as on the web; the back end looks into the first name, last name, phone, e-mail and address, ignoring case,
  accents and spaces.
- **Appointment history:** `GET /api/customers/{id}/appointments` gives the appointments of a customer, the most
  recent first, which the timeline keeps; an appointment is upcoming from its start in France on. A customer the back
  end does not know (404) is told.
- **Next and last appointments:** `GET /api/customers/{id}/appointment-dates` gives the next and the last
  appointment of a customer, as on the web. They are asked again each time the details are shown and when they are
  pulled down; the next one opens the appointment form of its day.
- **Customer form:** adding (`POST /api/customers`) and changing (`PUT /api/customers/{id}`) a customer share one
  full-screen form, which applies the rules of the back end before sending (`feature/customers/CustomerForm.kt`:
  required fields, French phone number, e-mail in lower case, maximum lengths). Addresses are suggested by
  `GET /api/addresses` from 3 characters, once the typing pauses; when that service fails, the address typed is kept
  as it is. An e-mail address that is already another customer's is refused by the back end (409, `email_used`), and
  told under its field until it is changed. The customer saved shows in the list at once, then the list is loaded
  again. The form lives in an activity-scoped `ViewModel`, so a rotation keeps what was typed.
- **Call and directions:** the call button of each card of the list, and *Appeler* on the details, open the
  dialer with the number (`ACTION_DIAL`: the call is never placed by the app, and no permission is needed);
  *Itinéraire* opens a Google Maps directions URL to the address, from where the user is, which the Google Maps app
  handles, or the browser without it.
- **Appointments:** each day shown asks, together, `GET /api/appointments` from midnight to midnight in France,
  `GET /api/working-hours` and `GET /api/absences` of that day. `feature/appointments/DaySchedule.kt` cuts the day as
  the web agenda does: from the start of the morning to the end of the afternoon, widened to every appointment, in
  half hours of the working hours; a half hour without an appointment is free unless an absence takes it. The town is
  what follows the postal code in the address. The days stay in the `ViewModel` until sign-out, shown while they load
  again.
- **Route of the day:** `GET /api/day-route?road=false` gives the departure address of the administrator and the appointments
  of the day in France, in their order, as on the web's route page (`feature/route/`). The app builds a Google Maps
  directions URL from them: origin and destination at the departure address, the customers' addresses as waypoints,
  by car. Its origin and destination being the same, every appointment is a waypoint, and a Google Maps URL takes at
  most 9 of them, so a day with more is refused rather than cut. `road=false` spares the back end the road of the
  day, which Google Maps draws itself.
- **Changing an appointment:** the form ports the logic of the web app's form (`feature/appointments/`
  `AppointmentForm.kt`, `Proximity.kt`): each month shown asks the same three calls for the whole month, and `GET
  /api/free-slots`, which gives its free half hours, each with the customers of the appointments beside it: the back end
  works them out, for the web too (`FreeDays.kt`, `FreeDaysLoader.kt`). Then `GET
  /api/planning-settings` says whether the roads are distances or driving times, and `GET /api/customers/{id}/distances`
  gives the roads to the customers that can change what is shown, each asked once: those beside a free slot of the day
  chosen first, then those beside a free slot of the month. The back end measures about 4 new roads a second, so they
  are asked 20 at a time, one request after the other, each answered within a few seconds. `GET
  /api/appointments/travels` gives the roads from each appointment of the day chosen to the next one, each day asked
  once. The free half hours during an absence can still be chosen, as on the web. `POST /api/appointments` adds an appointment and `PUT
  /api/appointments/{id}` saves a change, with the start in France; the back end refuses an overlap (409 Conflict). The
  customer of a new appointment is searched among the customers already loaded, as the list does. `DELETE
  /api/appointments/{id}` answers without content (204). The form lives in an activity-scoped `ViewModel`, so a rotation
  keeps what was chosen.
- **Next slots:** `feature/appointments/SlotSearch.kt` takes the first slot that `GET /api/free-slots` says to
  suggest, over today and the next 3 months, asked a month at a time when the form opens: for half an hour on the phone,
  and for the duration chosen in the car, asked again when it changes. The near one
  follows the rules of the calendar; its roads are asked 10 at a time, in the order of the free slots, until every
  free slot before one near is known to be far, and a road missing or failed is not near, as on the web.
- **App updates:** each time the *Réglages* tab shows, `feature/update/` asks GitHub for the release of the app
  (`BuildConfig.UPDATE_RELEASE`: `latest` for production, `tags/test` for "Ramonage test", none for "Ramonage local")
  and reads the version in the name of its APK, `ramonage-<version>.apk`, which every release must follow. Only a higher
  version is offered; a failure offers nothing. The APK is written straight into a `PackageInstaller` session, whose
  confirmation, and the permission to install apps, are Android's own. `PackageAppInstaller` is left out of the
  coverage, as it only calls the system.
- **Android Auto:** `RamonageCarService` only accepts Android Auto, by its signature (`car_hosts.xml`). The car draws
  the screens from templates, so they cannot be Compose: each is a `Screen` in the folder of its feature, with a
  `ViewModel` over the repositories of the phone app. They are tested with `app-testing` on Robolectric, and tried on
  the Desktop Head Unit (see [Android Auto on a computer](#android-auto-on-a-computer)). The map of the day is drawn by
  the app itself (`feature/route/CarMap.kt`), as the car's own map cannot show a road: the tiles of the Plan IGN, through
  the back end as on the web, are kept in memory, and the customers show before the road, which takes longer. It shows in
  a window on a virtual display (`CarMapWindow.kt`): drawn straight on the surface of the car, it could not be drawn again
  after the process of the app has ended. The position comes from Android's own `LocationManager`, only while this screen
  shows.
- **Icons:** [Lucide](https://lucide.dev) icons redrawn as vector drawables, under the ISC license: see
  [`third_party/icons/`](third_party/icons/).
- **Fonts:** variable fonts from [google/fonts](https://github.com/google/fonts), reduced to the Latin characters
  with fontTools (Inter at its text optical size), under the SIL Open Font License: see
  [`third_party/fonts/`](third_party/fonts/). The "Sign in with Google" button keeps Roboto, as Google's branding
  guidelines require.
- **Java:** Gradle and the Android build run on JDK 17 or later; the tests run on JDK 21, which Robolectric requires
  for API 37, downloaded by Gradle (foojay toolchain resolver) when it is not installed.

## Repository layout

```
app/                         the Android app (Gradle module :app), package com.gbetton.ramonage
  src/main/kotlin/
    AppContainer.kt          the objects shared by the screens
    core/network/            HTTP client, error handling and CSRF token of the API
    core/session/            the session cookies, kept encrypted
    core/ui/                 components shared by the screens
    core/ui/theme/           colors and Material theme
    feature/<name>/          one folder per feature: screen, ViewModel, repository
  src/test/kotlin/           unit and UI tests (Robolectric), mirroring src/main
  src/debug/                 settings of debug builds only (plain HTTP for the local back end)
third_party/                 licenses of the bundled fonts and icons
config/android-auto/         screens of real cars, for the Desktop Head Unit
config/detekt/               detekt rules on top of the defaults
gradle/libs.versions.toml    versions of the dependencies and plugins
scripts/                     local checks, also run by CI
```

## Getting started

### Prerequisites

- JDK 17 or later (the one of Android Studio works).
- The Android SDK with the platform `android-37.2`, for example through Android Studio. Point to it with the
  `ANDROID_HOME` environment variable, or with `sdk.dir=<path>` in `local.properties` (Android Studio writes it).
- An emulator or an Android device with Android 10 or later.
- Docker, for the secret check of `scripts/check.sh`.
- The Ramonage back end running locally: see the [ramonage-web README](https://github.com/gbetton/ramonage-web#readme)
  (`./gradlew :backend:bootRun`, on port 8080).

### Back end URL

Debug builds reach `http://localhost:8080/` by default: the device's own port 8080, forwarded to the computer's
by `adb reverse`, on the emulator and on a device connected by USB alike. Android 17 forbids apps the addresses of
the local network, such as `10.0.2.2` (the computer seen from the emulator), without the `ACCESS_LOCAL_NETWORK`
runtime permission; the device's localhost needs none.

- `./gradlew :app:installDebug` forwards the port of every connected device after installing the app, or only of
  the device named by `ANDROID_SERIAL` when it is set
  (task `reverseBackendPort`).
- From Android Studio, or after reconnecting a device or restarting the emulator, forward it by hand:
  ```sh
  adb reverse tcp:8080 tcp:8080
  ```

To use another back end, set its URL in `local.properties` (ignored by Git) or on the command line; the URL is the
root of the back end, and the app calls the API under `api/`:

```properties
# local.properties
ramonage.backendUrl.debug=http://localhost:9090/
```

```sh
./gradlew :app:installDebug -Pramonage.backendUrl.debug=http://localhost:9090/
```

Debug builds allow plain HTTP, for the local back end; release builds only allow HTTPS. A release build has no
default back end: it fails unless `ramonage.backendUrl.release` is set.

The `staging` build type is a debug build of the test instance, at `https://ramonage-betton-test.web.app/` (its
front end forwards `api/` to its back end), in HTTPS only; `ramonage.backendUrl.staging` changes it. It is named
"Ramonage test", with the application id `com.gbetton.ramonage.staging`, next to "Ramonage local":

```sh
./gradlew :app:installStaging
```

### Test releases

After each merge into `main`, the `Test release` job of CI builds "Ramonage test" and publishes it as the only APK of the
[`test`](https://github.com/gbetton/ramonage-android/releases/tag/test) pre-release (`scripts/publish-test-release.sh`),
where the app finds its updates. It needs, in the settings of the GitHub repository (*Secrets and variables* >
*Actions*):

| Name | Kind | Value |
| --- | --- | --- |
| `TEST_KEYSTORE_BASE64` | secret | the keystore of the test app, in Base64 |
| `TEST_KEYSTORE_PASSWORD` | secret | its password |
| `TEST_GOOGLE_CLIENT_ID` | variable | the value of `ramonage.googleClientId.staging` below |
| `TEST_FIREBASE_PROJECT_ID`, `TEST_FIREBASE_APP_ID`, `TEST_FIREBASE_API_KEY` | variables | the values of `ramonage.firebase.*.staging`, see [Firebase](#firebase) |

The keystore is a PKCS12 file whose key is named `ramonage-test`. Keep a copy of it: an app signed with another key has
to be uninstalled first. To create it, and to give it to GitHub (zsh):

```sh
mkdir -p ~/.android && cd ~/.android
read -rs "PASSWORD?Keystore password (8 characters or more): " && export PASSWORD
keytool -genkeypair -keystore ramonage-test.keystore -storetype PKCS12 -alias ramonage-test -keyalg RSA \
  -keysize 3072 -validity 10000 -dname "CN=Ramonage test" -storepass:env PASSWORD
base64 -i ramonage-test.keystore | gh secret set TEST_KEYSTORE_BASE64 --repo gbetton/ramonage-android
printf %s "$PASSWORD" | gh secret set TEST_KEYSTORE_PASSWORD --repo gbetton/ramonage-android
keytool -J-Duser.language=en -list -v -keystore ramonage-test.keystore -storepass:env PASSWORD | grep SHA1
unset PASSWORD
```

Google then needs the SHA-1 fingerprint shown: see [Google sign-in](#google-sign-in). To build the same app on a
computer, name the keystore in `local.properties`; without it, the staging build type is signed with the debug key, and
never offers an update:

```properties
# local.properties
ramonage.staging.keystore=<home directory>/.android/ramonage-test.keystore
ramonage.staging.keystorePassword=<its password>
```

### Google sign-in

The app signs in with the OAuth client of the back end's instance, the one of its `GOOGLE_CLIENT_ID`: the "Web"
client, never the "Android" one. Set its client ID in `local.properties`, one per app; without it, the app builds and
its sign-in says that it is not configured:

```properties
# local.properties
# "Ramonage local" (debug build type): the GOOGLE_CLIENT_ID of the local back end
ramonage.googleClientId.local=<client ID of the local back end>.apps.googleusercontent.com
# "Ramonage test" (staging build type): the GOOGLE_CLIENT_ID of the test instance
ramonage.googleClientId.staging=<client ID of the test instance>.apps.googleusercontent.com
```

A release build takes the client of its own instance from `ramonage.googleClientId.release`, with no default.

In the same Google Cloud project, Google also needs an OAuth client of type "Android" for each package name and
signing certificate: `com.gbetton.ramonage.debug`, and `com.gbetton.ramonage.staging` in the test instance's
project, with the SHA-1 fingerprint of the key that signs each of them (for the test app, the one of
[Test releases](#test-releases)); the one of the debug keystore is given by:

```sh
keytool -J-Duser.language=en -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android | grep SHA1
```

### Firebase

The notifications come through Firebase Cloud Messaging, from the Firebase project of the back end's instance: Firebase
refuses to send to the phones of another project. Each app is registered there (*Project settings* > *Your apps*) by its
package name: `com.gbetton.ramonage.debug` and `com.gbetton.ramonage.staging`, both in the project of the test
instance. Set what the `google-services.json` offered there says in `local.properties`; without it, the app builds and
is never notified:

```properties
# local.properties
# "Ramonage local"; the same three with .staging for "Ramonage test"
ramonage.firebase.projectId.local=<project_info.project_id>
ramonage.firebase.appId.local=<client_info.mobilesdk_app_id of com.gbetton.ramonage.debug>
ramonage.firebase.apiKey.local=<api_key.current_key>
```

A release build takes them from `ramonage.firebase.*.release`. The key is not a secret, as each APK holds it, but it is
not committed. For the local back end to send messages, start it with `RAMONAGE_PHONES_FIREBASE_PROJECT` set to the same
project, after `gcloud auth application-default login`.

The device needs a Google account, an administrator of the instance to be let in.

When Google does not know the OAuth client (no "Android" client, or another SHA-1), Credential Manager reports it as
if the account picker had been closed, and the app shows no error. The log tells:
`adb logcat -s GoogleSignIn` shows the type and message Credential Manager gave.

### Build, install and run

```sh
./gradlew :app:assembleDebug    # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug     # installs it on the running emulator or connected device
```

Or open the folder in Android Studio and run the `app` configuration. The debug app is named "Ramonage local" and has
the application id `com.gbetton.ramonage.debug`, so it can live next to the test app ("Ramonage test",
`./gradlew :app:installStaging`) and a release build.

### Android Auto on a computer

The Desktop Head Unit shows on the computer what the car would. Install *Android Auto Desktop Head Unit Emulator* in
Android Studio (*SDK Manager* > *SDK Tools*), and the app on a phone connected by USB. In the settings of Android Auto on
the phone, tap *Version* several times to show the developer settings, and turn on *Unknown sources* there; if Ramonage
does not appear among the apps of the car, force-stop Android Auto and connect again. Then:

```sh
~/Library/Android/sdk/extras/google/auto/desktop-head-unit --usb
```

To try the app on the screen of an electric Peugeot Partner (10 inches, 1920 x 720), add its profile, from the root of the
repository:

```sh
~/Library/Android/sdk/extras/google/auto/desktop-head-unit --usb -c config/android-auto/peugeot-partner.ini
```

Peugeot does not publish the size of this screen for the Partner: the profile takes the one of the same 10-inch i-Connect
in the 408.

The simulated car may count as moving, which locks the keyboard: type `restrict none` in the terminal of the Desktop Head
Unit to unlock it.

In a real car, Android Auto only shows such an app when it comes from a trusted source, such as Google Play.

### Tests and checks

| Command | What it does |
| --- | --- |
| `./gradlew :app:testDebugUnitTest` | unit and UI tests (Robolectric, no emulator needed) |
| `./gradlew :app:koverHtmlReportDebug` | coverage report in `app/build/reports/kover/htmlDebug/` |
| `./gradlew spotlessApply` | formats Kotlin, Gradle scripts and other text files |
| `./gradlew detekt` | static analysis, report in `build/reports/detekt/` |
| `./gradlew :app:lintDebug` | Android Lint, report in `app/build/reports/` |
| `./gradlew checkAll` | everything above, as checks, plus the debug build |
| `scripts/check.sh --format` | formats, then runs the script tests, the secret check and `checkAll` |
| `./gradlew :app:recordRoborazziDebug --tests '*UserGuideScreenshots'` | takes the screenshots of the [user guide](#user-guide) again, in `docs/images/` |

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): one branch and one pull request per change, Conventional Commits, and
`scripts/check.sh --format` before each commit. CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs the
same checks, and the commit message check, on every pull request. Claude also reviews every pull request
([`.github/workflows/claude-review.yml`](.github/workflows/claude-review.yml)) with inline comments, which it resolves
once fixed.

Code conventions:

- Organize code by feature; UI code does not call the network directly: it goes through a `ViewModel` and a
  repository.
- No hard-coded user-facing strings: they live in `strings.xml`.
- Formatting follows [`.editorconfig`](.editorconfig) (4 spaces for Kotlin, 2 elsewhere, lines up to 120
  characters) and is applied by Spotless; use trailing commas in multi-line lists.
- Suppressing a lint or static analysis rule requires a comment that explains why.
- Add or update tests with every change; every bug fix comes with a test that fails without the fix, when practical.
- Never commit secrets, local configuration (`local.properties`), signing keys or personal data: tests and
  screenshots use made-up data, and e-mail addresses at `example.com`.
