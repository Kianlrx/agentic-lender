# Web application

React 18 and Vite prototype for Firebase email/password authentication and a
shared loan-application pipeline.

## Requirements

- Node.js and npm
- Firebase project configured as described in [Firebase setup](../firebase/README.md)

## Run locally (PowerShell)

```powershell
cd web-app
npm.cmd install
npm.cmd run dev
```

Open the localhost URL printed by Vite (normally `http://localhost:5173/`).
`npm.cmd` invokes the Windows command shim and works when PowerShell script
execution policy blocks `npm.ps1`.

## Local role testing

Use Node.js 22 and a JDK 21 or newer on PATH. From web-app, run
`npm.cmd run emulators` in one terminal and `npm.cmd run dev:roles` in another.
Open the address printed by Vite. The sign-in page identifies the local
environment. The Auth and Firestore emulators use ports 9099 and 8080.
Accounts and applications last for the emulator session.

Choose Applicant, Broker or Underwriter when creating a test account.
The local Auth emulator sets the role claim. An applicant can submit and
track their own cases. Underwriters can submit, assign a case using a registered
broker's email, and decide applications with Applied status. Brokers can edit
contact fields on assigned cases. Original submitted answers stay available
for review. AI analysis runs only in the connected portal.

The emulator uses the demo-agentic-lender project and tests/local.rules.
The default dev command and production build use the shared Firebase project.

## Underwriter application review

Selecting an application from the pipeline or search opens its review page.
The page shows the submitted application, agent assessment details, and
underwriter approve/deny actions. **Start AI Analysis** calls the AI engine's
authenticated API; it does not depend on the Firestore listener in
`ai-engine/watch.py`.

Run the API separately as described in [the AI engine README](../ai-engine/README.md).
The local API URL defaults to `http://127.0.0.1:8000`; set `VITE_AI_API_URL`
at web-app build time when hosting it elsewhere. Deploy the updated Firestore
rules to let signed-in users read agent assessment documents.

Approve records `status: "Approved"` and deny records `status: "Declined"` in
Firestore. Neither action currently triggers the ledger. The connected portal reads roles from Firebase Auth custom claims.
Staff provisioning is described in the [Firebase guide](../firebase/README.md).

## Build and preview

```powershell
npm.cmd run build
npm.cmd run preview
```

## Firebase and application behavior

The Firebase web configuration is in `src/firebase.js`; it targets the
`benchodlender` project shared with the Android app. Enable Email/Password
Authentication and deploy the repository Firestore rules before trying
sign-in or Firestore operations. Setup and the rules' security limitations are
documented in [the Firebase README](../firebase/README.md).

The application form writes records to `applications` with flat borrower and
loan fields plus the full form in `applicationData`. In the shared project, applicants submit applications,
brokers read assigned cases and underwriters review the full pipeline and
record decisions. See [Firebase setup](../firebase/README.md).

The form collects underwriting details and AI-analysis consent in
`applicationData` and `consent`. The AI engine can read these applications
from the shared Firestore collection when configured.