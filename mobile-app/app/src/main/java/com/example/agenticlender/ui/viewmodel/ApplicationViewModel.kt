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
    val errorMessage: String? = null
)

class ApplicationViewModel(
    private val repository: ApplicationRepository = ApplicationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ApplicationUiState())
    val uiState: StateFlow<ApplicationUiState> = _uiState.asStateFlow()

    private var currentJob: Job? = null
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
        auth.addAuthStateListener(authListener)
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        super.onCleared()
    }

    fun observeApplication(uid: String) {
        if (activeUid == uid && currentJob?.isActive == true) return
        activeUid = uid
        currentJob?.cancel()
        _uiState.value = ApplicationUiState(isLoading = true)
        currentJob = viewModelScope.launch {
            repository.getApplicationStream(uid).catch { error ->
                _uiState.value = ApplicationUiState(errorMessage = error.localizedMessage)
            }.collect { appData ->
                val step1Complete = appData.firstName.isNotBlank() && (appData.streetAddress.isNotBlank() || appData.address.isNotBlank())
                val step1HasAny = listOf(
                    appData.firstName, appData.lastName, appData.dob, appData.phone, appData.email,
                    appData.streetAddress, appData.city, appData.county, appData.postcode, appData.address,
                    appData.householdStatus, appData.coFirstName, appData.coLastName
                ).any { it.isNotBlank() && it != "Not provided" && it != "Not specified" }
                val step1 = when {
                    step1Complete -> StepStatus.COMPLETED
                    step1HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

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

                val step3Complete = appData.rentOrMortgage.isNotBlank()
                val step3HasAny = listOf(
                    appData.creditCardLimit, appData.existingLoanRepayment, appData.rentOrMortgage, appData.otherMonthlyCommitments
                ).any { it.isNotBlank() }
                val step3 = when {
                    step3Complete -> StepStatus.COMPLETED
                    step3HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                val step4Complete = appData.depositAmount.isNotBlank() && appData.primaryBank.isNotBlank()
                val step4HasAny = listOf(
                    appData.depositAmount, appData.depositSource, appData.assetsValue, appData.primaryBank
                ).any { it.isNotBlank() }
                val step4 = when {
                    step4Complete -> StepStatus.COMPLETED
                    step4HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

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

                val docCount = listOf(appData.isPassportUploaded, appData.isPayslipUploaded, appData.isBankStatementUploaded, appData.isAddressProofUploaded).count { it }
                val step7 = when {
                    docCount >= 2 -> StepStatus.COMPLETED
                    docCount >= 1 -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

                val step8HasAny = appData.consentDataProcessing || appData.consentCreditCheck || appData.consentValuation || appData.consentAiAnalysis || appData.consentTerms || appData.signature.isNotBlank()
                val step8 = when {
                    appData.isApplicationSubmitted -> StepStatus.COMPLETED
                    step8HasAny -> StepStatus.IN_PROGRESS
                    else -> StepStatus.NOT_STARTED
                }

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

    fun saveDraftData(data: Map<String, Any?>, onComplete: () -> Unit = {}) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid ?: return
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

    fun savePersonalDetails(
        data: Map<String, Any?>,
        userUpdates: Map<String, Any?>,
        onComplete: () -> Unit = {}
    ) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid ?: return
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

    fun submitApplication(data: Map<String, Any?>, onComplete: () -> Unit = {}) {
        val uid = activeUid ?: FirebaseAuth.getInstance().currentUser?.uid ?: return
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

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(successMessage = null, errorMessage = null)
    }
}
