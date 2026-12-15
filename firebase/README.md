# Firebase setup

The web and Android apps use the `benchodlender` Firebase project. In Firebase, enable Email/Password sign-in, Cloud Firestore in Native mode, and Cloud Storage. Register the Android package `com.example.agenticlender` and place its `google-services.json` in `mobile-app/app/`.

## Mortgage application access

| Account | Permissions |
|---|---|
| Applicant | Sign up, prepare a private Android draft, and submit an application. Submitted forms are write-only for applicants. Android keeps a receipt. |
| Broker | Read applications, AI assessments, and attachments assigned to the broker's Firebase UID. |
| Underwriter | Read all submitted applications and record one approval or decline per application. Run consented AI assessments. |

Firestore rules protect application data and AI assessments. Storage rules read the corresponding Firestore application when authorizing attachment downloads. The AI API checks the underwriter claim before using its Admin SDK credentials. User profiles and private chats use their existing owner permissions.

The Android flow uses one submission per Firebase account. The web form can submit multiple applications.

## Provision staff and assign applications

Run the access script from the repository root with Firebase Admin credentials in Application Default Credentials and the `firebase-admin` dependency from `ai-engine/requirements.txt`. Verify the staff account and copy its UID from Firebase Authentication before assigning a role. Broker assignments use the email of an existing account with the broker claim.

```powershell
python firebase/manage_access.py --project benchodlender set-role UNDERWRITER_UID underwriter
python firebase/manage_access.py --project benchodlender set-role BROKER_UID broker
python firebase/manage_access.py --project benchodlender assign-broker APPLICATION_ID broker@example.org
python firebase/manage_access.py --project benchodlender unassign-broker APPLICATION_ID
```

Ask staff to sign in again after provisioning so their ID tokens carry the new claims. To remove broker access to an application immediately, clear its assignment. Role changes take effect as clients obtain updated ID tokens.

## Test and deploy

Install the Firebase CLI and a Java version supported by the emulator. From the repository root, run the rules tests in the demo project.

```powershell
npm.cmd --prefix web-app install
firebase emulators:exec --project demo-agentic-lender --only firestore,storage "npm.cmd --prefix web-app run test:rules"
```

For the first rollout, apply the new rules before enabling broker accounts. Then clear any unverified `brokerUid` values and backfill assignments from a trusted source. The earlier rules allowed clients to modify application data, including owner and decision fields.

Underwriters can read existing web and flat Android submissions. Before switching Android clients over, copy any verified, unfinished Android draft into `applicationDrafts/{uid}`. The old app sometimes kept two copies of a record. Use the verified owner UID and the most recent legitimate saved form.

Android now uploads attachments to `mortgageApplications/{uid}/mobile-{uid}/` and stores object paths. Before exposing any legacy attachments to staff, verify ownership, move them into the matching application folder, and revoke previously issued download tokens for legacy objects. Configure the Storage bucket's [browser CORS policy](https://firebase.google.com/docs/storage/web/download-files#cors_configuration) for the web app origins so staff can download attachments through the authenticated SDK.

Release the updated web app, Android app, and AI API with the rules. Older clients rely on application permissions that the new rules remove. Run the deploy command from the repository root.

```powershell
firebase deploy --project benchodlender --only firestore:rules,storage
```

Firebase may prompt you to grant the Storage Rules service agent access to Firestore. Accept that prompt for the project to enable cross-service attachment checks.
