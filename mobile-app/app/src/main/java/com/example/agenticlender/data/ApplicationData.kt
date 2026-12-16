package com.example.agenticlender.data

data class ApplicationData(
    // Personal Details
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

    // Employment & Income
    val employerName: String = "",
    val jobTitle: String = "",
    val employmentType: String = "",
    val yearsAtEmployer: String = "",
    val grossAnnualIncome: String = "",
    val additionalIncome: String = "",
    val netMonthlyIncome: String = "",

    // Debts & Commitments
    val creditCardLimit: String = "",
    val existingLoanRepayment: String = "",
    val rentOrMortgage: String = "",
    val otherMonthlyCommitments: String = "",

    // Deposit & Assets
    val depositAmount: String = "",
    val depositSource: String = "",
    val assetsValue: String = "",
    val primaryBank: String = "",

    // Loan Request
    val applicationType: String = "Mortgage",
    val loanAmount: String = "",
    val loanPurpose: String = "",
    val loanTermYears: String = "",
    val rateType: String = "",
    val existingFirstMortgageBalance: String = "",
    val estimatedHomeEquity: String = "",
    val requestedCreditLimit: String = "",
    val drawPeriodYears: String = "",

    // Property Details
    val purchasePrice: String = "",
    val estimatedHomeValue: String = "",
    val propertyAddress: String = "",
    val propertyType: String = "",
    val occupancyType: String = "",
    val existingMortgageLender: String = "",
    val berRating: String = "",

    // Documents
    val isPassportUploaded: Boolean = false,
    val isPayslipUploaded: Boolean = false,
    val isBankStatementUploaded: Boolean = false,
    val isAddressProofUploaded: Boolean = false,

    // Consent & Declarations
    val consentDataProcessing: Boolean = false,
    val consentCreditCheck: Boolean = false,
    val consentValuation: Boolean = false,
    val consentAiAnalysis: Boolean = false,
    val consentTerms: Boolean = false,
    val signature: String = "",
    val isApplicationSubmitted: Boolean = false,
    val status: String = "Draft",

    // Timestamps
    val createdAt: com.google.firebase.Timestamp? = null,
    val updatedAt: com.google.firebase.Timestamp? = null,
    val submittedAt: com.google.firebase.Timestamp? = null
)
