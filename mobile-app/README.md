# Android Mobile App

Agentic Lender is a native Android prototype for retail borrowers applying for a Mortgage or Home Equity Line of Credit (HELOC). It is built with Kotlin, Jetpack Compose, Firebase Authentication, and Cloud Firestore.

The app lets borrowers create an account, complete a loan application, upload documents, chat with a broker, and track their application status in real-time.

## Key Features

- Email and password signup, login, password reset, and email verification
- Borrower profile stored in Firebase (`users/{uid}`)
- Mortgage or HELOC application workflow with multi-step validation
- Single active application tracking per user
- Draft auto-saving and instant resume
- Detailed review screen before final submission
- Estimated borrowing capacity and monthly repayment calculator
- LTI, DTI, and LTV ratio calculations
- Prototype risk level scoring (Low, Medium, or High)
- BER rating selection for Green Mortgage 0.25% APR rate discount
- AI property valuation and market price comparison
- Document status tracking (Passport, Payslips, Bank Statements, Utility Bills)
- Real-time chat messaging with an assigned broker

## Application Stages

- **Draft** — Application form is actively being filled out
- **Applied** — Application submitted for processing
- **AI Deliberate** — AI Engine is assessing loan risk and property valuation
- **Conditionally Approved** — Approved pending additional documentation
- **Underwriter Approved** — Financial details verified by an underwriter
- **Final Approval** — Application approved and ready for funding
- **Closed** — Mortgage setup complete
- **Declined** — Application was not approved

## Requirements

- Android Studio with the Android SDK and Java 17/21+ JDK. You do not need to install Gradle separately; the checked-in Gradle wrapper manages setup automatically.
- An Android emulator or physical device with API level 34 or later.
- Firebase setup completed as described in [the Firebase README](../firebase/README.md).

The checked-in `app/google-services.json` targets package `com.example.agenticlender`.

## Open and Run

Open the `mobile-app` folder in Android Studio, allow Gradle sync to complete, then select the `app` run configuration and an emulator/device.

From PowerShell, the available build and test commands are:

```powershell
cd mobile-app
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

## Firebase Data & Integration

- **User Profiles:** `users/{uid}`
- **Loan Applications:** `applications/{uid}` and `applications/mobile-{uid}`
- **Messages:** `chats/{uid}/messages/{messageId}`
- **Uploaded Documents:** `documents/{uid}/{docId}` and `mortgageApplications/{uid}/mobile-{uid}/{fileName}`

When a borrower submits an application, the app populates top-level metadata (`borrower`, `applicantEmail`, `phone`, `loanRequested`, `status`, `createdBy`) under `applications/{uid}` and `applications/mobile-{uid}`, making applications immediately visible to the web admin portal, underwriter review dashboard, and AI committee engine.
