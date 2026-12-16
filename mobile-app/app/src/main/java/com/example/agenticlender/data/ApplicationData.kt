package com.example.agenticlender.data

// Holds all the data for a mortgage or loan application in the app.
// It stores inputs from all 8 form steps, document upload statuses, payment records, and timestamps.
data class ApplicationData(
    // Step 1: Personal Details (Primary & Co-Applicant)
    val firstName: String = "",
    val lastName: String = "",
    val dob: String = "",
    val phone: String = "",
    val email: String = "",
    val streetAddress: String = "",
    val city: String = "",
    val county: String = "",
    val postcode: String = "",
    val address: String = "",
    val householdStatus: String = "",
    val dependants: String = "0",
    val isJointApplication: Boolean = false,
    val coFirstName: String = "",
    val coLastName: String = "",
    val coEmail: String = "",
    val coPhone: String = "",
    val coDob: String = "",
    val coRelationship: String = "",

    // Step 2: Employment & Income
    val employerName: String = "",
    val jobTitle: String = "",
    val employmentType: String = "",
    val yearsAtEmployer: String = "",
    val grossAnnualIncome: String = "",
    val additionalIncome: String = "",
    val netMonthlyIncome: String = "",

    // Step 3: Debts & Monthly Commitments
    val creditCardLimit: String = "",
    val existingLoanRepayment: String = "",
    val rentOrMortgage: String = "",
    val otherMonthlyCommitments: String = "",

    // Step 4: Savings, Deposit & Assets
    val depositAmount: String = "",
    val depositSource: String = "",
    val assetsValue: String = "",
    val primaryBank: String = "",

    // Step 5: Loan Request Details
    val applicationType: String = "Mortgage",
    val loanAmount: String = "",
    val loanPurpose: String = "",
    val loanTermYears: String = "",
    val rateType: String = "",
    val existingFirstMortgageBalance: String = "",
    val estimatedHomeEquity: String = "",
    val requestedCreditLimit: String = "",
    val drawPeriodYears: String = "",

    // Step 6: Property Details
    val purchasePrice: String = "",
    val estimatedHomeValue: String = "",
    val propertyAddress: String = "",
    val eircode: String = "",
    val propertyType: String = "",
    val occupancyType: String = "",
    val existingMortgageLender: String = "",
    val berRating: String = "",

    // Step 7: Document Upload Status (ID, Payslip, Bank Statement, Address Proof)
    val isPassportUploaded: Boolean = false,
    val isPayslipUploaded: Boolean = false,
    val isBankStatementUploaded: Boolean = false,
    val isAddressProofUploaded: Boolean = false,

    // Step 8: Consents, Declarations & Submission Status
    val consentDataProcessing: Boolean = false,
    val consentCreditCheck: Boolean = false,
    val consentValuation: Boolean = false,
    val consentAiAnalysis: Boolean = false,
    val consentTerms: Boolean = false,
    val signature: String = "",
    val isApplicationSubmitted: Boolean = false,
    val status: String = "Draft",

    // Fast-Track Payment Details (Stripe fees & transaction receipts)
    val fastTrackAppraisalPaid: Boolean = false,
    val fastTrackVerificationPaid: Boolean = false,
    val fastTrackFeeAmount: Double = 0.0,
    val fastTrackGateway: String = "",
    val fastTrackTransactionId: String = "",
    val fastTrackPaidAt: String = "",

    // Timestamps from Firestore database
    val createdAt: com.google.firebase.Timestamp? = null,
    val updatedAt: com.google.firebase.Timestamp? = null,
    val submittedAt: com.google.firebase.Timestamp? = null
)


