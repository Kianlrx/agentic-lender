package com.example.agenticlender.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.agenticlender.data.ApplicationData
import com.example.agenticlender.data.ApplicationRepository
import com.example.agenticlender.ui.screens.StepStatus
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

// Holds the UI state for the mortgage application screens.
// Contains current application details, progress for all 8 steps, loading status, and alert messages.
data class ApplicationUiState(
    val applicationData: ApplicationData = ApplicationData(),
    val step1Status: StepStatus = StepStatus.NOT_STARTED,
    val step2Status: StepStatus = StepStatus.NOT_STARTED,
    val step3Status: StepStatus = StepStatus.NOT_STARTED,
    val step4Status: StepStatus = StepStatus.NOT_STARTED,
    val step5Status: StepStatus = StepStatus.NOT_STARTED,
    val step6Status: StepStatus = StepStatus.NOT_STARTED,
    val step7Status: StepStatus = StepStatus.NOT_STARTED,
    val step8Status: StepStatus = StepStatus.NOT_STARTED,
    val isLoading: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null,
)

// ViewModel for managing application state, syncing live data from Firestore,
// calculating step completion status, and saving drafts or submitting the application.
class ApplicationViewModel(
    private val repository: ApplicationRepository = ApplicationRepository()
) : ViewModel() {

    // Internal state flow holding the latest UI state
    private val _uiState = MutableStateFlow(ApplicationUiState())
    // Exposed read-only StateFlow for Compose screens to observe
    val uiState: StateFlow<ApplicationUiState> = _uiState.asStateFlow()

    // Active coroutine job listening for live updates from Firestore
    private var currentJob: Job? = null
    // User ID of the currently signed-in user being observed
    private var activeUid: String? = null
    private val auth = FirebaseAuth.getInstance()
    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        if (uid == null) {
            currentJob?.cancel()
            activeUid = null
            _uiState.value = ApplicationUiState()
        } else {
            observeApplication(uid)
        }
    }

    init {
        observeApplication(auth.currentUser?.uid)
        auth.addAuthStateListener(authListener)
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        super.onCleared()
    }

    // Connects to Firestore to stream real-time application updates for the user.
    // Automatically figures out if each step is NOT_STARTED, IN_PROGRESS, or COMPLETED.
    fun observeApplication(uid: String?) {
        // Reset state if no user is logged in
        if (uid.isNullOrBlank()) {
            currentJob?.cancel()
            currentJob = null
            activeUid = null
            _uiState.value = ApplicationUiState()
            return
        }
        // Don't restart the stream if we are already observing this user
        if (activeUid == uid && (currentJob?.isActive == true)) return
        activeUid = uid
        currentJob?.cancel()
        _uiState.value = ApplicationUiState(isLoading = true)
        currentJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            repository.getApplicationStream(uid).catch { error ->
                _uiState.value = ApplicationUiState(errorMessage = error.localizedMessage)
            }.collect { appData ->
                val step1Complete = appData.firstName.isNotBlank() && (appData.streetAddress.isNotBlank() || appData.address.isNotBlank())
                val step1HasAny = listOf(
                    appData.firstName, appData.lastName, appData.dob, appData.phone, appData.email,
                    appData.streetAddress, appData.city, appData.county, appData.postcode, appData.address,
                    appData.householdStatus, appData.coFirstName, appData.coLastName
                ).any { (it.isNotBlank() && it != "Not provided" && it != "Not specified") }
                val step1 = when {
                    step1Complete -> StepStatus.COMPLETED
                    step1HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 2: Employment & Income completion
                val step2Complete = appData.employerName.isNotBlank() && appData.grossAnnualIncome.isNotBlank()
                val step2HasAny = listOf(
                    appData.employerName, appData.jobTitle, appData.employmentType,
                    appData.yearsAtEmployer, appData.grossAnnualIncome, appData.additionalIncome, appData.netMonthlyIncome
                ).any { it.isNotBlank() }
                val step2 = when {
                    step2Complete -> StepStatus.COMPLETED
                    step2HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 3: Debts & Commitments completion
                val step3Complete = appData.rentOrMortgage.isNotBlank()
                val step3HasAny = listOf(
                    appData.creditCardLimit, appData.existingLoanRepayment, appData.rentOrMortgage, appData.otherMonthlyCommitments
                ).any { it.isNotBlank() }
                val step3 = when {
                    step3Complete -> StepStatus.COMPLETED
                    step3HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 4: Deposit & Assets completion
                val step4Complete = appData.depositAmount.isNotBlank() && appData.primaryBank.isNotBlank()
                val step4HasAny = listOf(
                    appData.depositAmount, appData.depositSource, appData.assetsValue, appData.primaryBank
                ).any { it.isNotBlank() }
                val step4 = when {
                    step4Complete -> StepStatus.COMPLETED
                    step4HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 5: Loan Request Details completion
                val step5Complete = (appData.loanAmount.isNotBlank() || appData.requestedCreditLimit.isNotBlank()) && (appData.loanTermYears.isNotBlank() || appData.drawPeriodYears.isNotBlank())
                val step5HasAny = listOf(
                    appData.loanAmount, appData.loanPurpose, appData.loanTermYears, appData.rateType,
                    appData.existingFirstMortgageBalance, appData.estimatedHomeEquity, appData.requestedCreditLimit, appData.drawPeriodYears
                ).any { it.isNotBlank() }
                val step5 = when {
                    step5Complete -> StepStatus.COMPLETED
                    step5HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 6: Property Details completion
                val step6Complete = (appData.purchasePrice.isNotBlank() || appData.estimatedHomeValue.isNotBlank()) && appData.propertyAddress.isNotBlank()
                val step6HasAny = listOf(
                    appData.purchasePrice, appData.estimatedHomeValue, appData.propertyAddress,
                    appData.propertyType, appData.occupancyType, appData.existingMortgageLender
                ).any { it.isNotBlank() }
                val step6 = when {
                    step6Complete -> StepStatus.COMPLETED
                    step6HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 7: Documents Upload (needs at least 2 documents uploaded to mark complete)
                val docCount = listOf(appData.isPassportUploaded, appData.isPayslipUploaded, appData.isBankStatementUploaded, appData.isAddressProofUploaded).count { it }
                val step7 = when {
                    docCount >= 2 -> StepStatus.COMPLETED
                    docCount >= 1 -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Check Step 8: Consents, Declarations & Application Submission
                val step8HasAny = appData.consentDataProcessing || appData.consentCreditCheck || appData.consentValuation || appData.consentAiAnalysis || appData.consentTerms || appData.signature.isNotBlank()
                val step8 = when {
                    appData.isApplicationSubmitted -> StepStatus.COMPLETED
                    step8HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                // Update UI state with latest data and calculated step progress
                _uiState.value = _uiState.value.copy(
                    applicationData = appData,
                    step1Status = step1,
                    step2Status = step2,
                    step3Status = step3,
                    step4Status = step4,
                    step5Status = step5,
                    step6Status = step6,
                    step7Status = step7,
                    step8Status = step8,
                    isLoading = false
                )
            }
        }
    }

    // Saves current form field changes as a draft in Firestore
    fun saveDraftData(data: Map<String, Any?>, onComplete: () -> Unit = {}) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "User is not logged in")
            onComplete()
            return
        }
        viewModelScope.launch {
            try {
                repository.saveDraft(uid, data)
                _uiState.value = _uiState.value.copy(successMessage = "Draft Saved Successfully ✅", errorMessage = null)
                onComplete()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Failed to save: ${e.localizedMessage}", successMessage = null)
                onComplete()
            }
        }
    }

    // Saves Personal Details form data to both the application draft and the user profile
    fun savePersonalDetails(
        data: Map<String, Any?>,
        userUpdates: Map<String, Any?>,
        onComplete: () -> Unit = {}
    ) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "User is not logged in")
            onComplete()
            return
        }
        viewModelScope.launch {
            try {
                repository.saveDraft(uid, data)
                repository.saveUserUpdates(uid, userUpdates)
                _uiState.value = _uiState.value.copy(successMessage = "Draft Saved Successfully ✅", errorMessage = null)
                onComplete()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Failed to save: ${e.localizedMessage}", successMessage = null)
                onComplete()
            }
        }
    }

    // Submits the finished mortgage application for review
    fun submitApplication(data: Map<String, Any?>, onComplete: () -> Unit = {}) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "User is not logged in")
            onComplete()
            return
        }
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(isLoading = true)
        viewModelScope.launch {
            try {
                repository.submitApplication(uid, data)
                if (auth.currentUser?.uid != uid) return@launch
                _uiState.value = _uiState.value.copy(successMessage = "Application Submitted Successfully 🎉", errorMessage = null)
                onComplete()
            } catch (e: Exception) {
                if (auth.currentUser?.uid != uid) return@launch
                _uiState.value = _uiState.value.copy(errorMessage = "Failed to submit: ${e.localizedMessage}", successMessage = null)
            } finally {
                if (auth.currentUser?.uid == uid) {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
            }
        }
    }

    // Saves info about an uploaded document (file name, type, date) into Firestore
    fun saveDocumentMetadata(docId: String, docData: Map<String, Any?>, onComplete: () -> Unit = {}) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onComplete()
            return
        }
        viewModelScope.launch {
            try {
                repository.saveDocumentMetadata(uid, docId, docData)
                onComplete()
            } catch (_: Exception) {
                onComplete()
            }
        }
    }

    // Saves fast-track payment details (appraisal or verification fee) after a Stripe transaction
    fun recordFastTrackPayment(
        serviceType: String,
        gateway: String,
        amount: Double,
        transactionId: String,
        onComplete: () -> Unit = {}
    ) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            _uiState.value = _uiState.value.copy(errorMessage = "User is not logged in")
            onComplete()
            return
        }
        val updates = mutableMapOf<String, Any?>(
            "fastTrackGateway" to gateway,
            "fastTrackTransactionId" to transactionId,
            "fastTrackFeeAmount" to (uiState.value.applicationData.fastTrackFeeAmount + amount),
            "fastTrackPaidAt" to java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        )
        if (serviceType == "Appraisal") {
            updates["fastTrackAppraisalPaid"] = true
        } else {
            updates["fastTrackVerificationPaid"] = true
        }
        viewModelScope.launch {
            try {
                repository.saveDraft(uid, updates)
                _uiState.value = _uiState.value.copy(
                    successMessage = "Fast-track $serviceType fee (€${String.format(java.util.Locale.US, "%.2f", amount)}) paid via $gateway! ID: $transactionId",
                    errorMessage = null
                )
                onComplete()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Failed to record payment: ${e.localizedMessage}",
                    successMessage = null
                )
                onComplete()
            }
        }
    }

    // Clears success or error banners from the screen
    fun clearMessages() {
        _uiState.value = _uiState.value.copy(successMessage = null, errorMessage = null)
    }
}


