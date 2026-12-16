package com.example.agenticlender.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ApplicationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun getApplicationStream(uid: String): Flow<ApplicationData> = callbackFlow {
        val listenerRegistration = db.collection("applications").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val appData = ApplicationData(
                        firstName = snapshot.getString("firstName") ?: "",
                        lastName = snapshot.getString("lastName") ?: "",
                        dob = snapshot.getString("dob") ?: "",
                        phone = snapshot.getString("phone") ?: "",
                        email = snapshot.getString("email") ?: "",
                        streetAddress = snapshot.getString("streetAddress") ?: "",
                        city = snapshot.getString("city") ?: "",
                        county = snapshot.getString("county") ?: "",
                        postcode = snapshot.getString("postcode") ?: "",
                        address = snapshot.getString("address") ?: "",
                        householdStatus = snapshot.getString("householdStatus") ?: "",
                        dependants = snapshot.getString("dependants") ?: "0",
                        isJointApplication = snapshot.getBoolean("isJointApplication") ?: false,
                        coFirstName = snapshot.getString("coFirstName") ?: "",
                        coLastName = snapshot.getString("coLastName") ?: "",
                        coEmail = snapshot.getString("coEmail") ?: "",
                        coPhone = snapshot.getString("coPhone") ?: "",
                        coDob = snapshot.getString("coDob") ?: "",
                        coRelationship = snapshot.getString("coRelationship") ?: "",

                        employerName = snapshot.getString("employerName") ?: "",
                        jobTitle = snapshot.getString("jobTitle") ?: "",
                        employmentType = snapshot.getString("employmentType") ?: "",
                        yearsAtEmployer = snapshot.getString("yearsAtEmployer") ?: "",
                        grossAnnualIncome = snapshot.getString("grossAnnualIncome") ?: "",
                        additionalIncome = snapshot.getString("additionalIncome") ?: "",
                        netMonthlyIncome = snapshot.getString("netMonthlyIncome") ?: "",

                        creditCardLimit = snapshot.getString("creditCardLimit") ?: "",
                        existingLoanRepayment = snapshot.getString("existingLoanRepayment") ?: "",
                        rentOrMortgage = snapshot.getString("rentOrMortgage") ?: "",
                        otherMonthlyCommitments = snapshot.getString("otherMonthlyCommitments") ?: "",

                        depositAmount = snapshot.getString("depositAmount") ?: "",
                        depositSource = snapshot.getString("depositSource") ?: "",
                        assetsValue = snapshot.getString("assetsValue") ?: "",
                        primaryBank = snapshot.getString("primaryBank") ?: "",

                        applicationType = snapshot.getString("applicationType") ?: "Mortgage",
                        loanAmount = snapshot.getString("loanAmount") ?: "",
                        loanPurpose = snapshot.getString("loanPurpose") ?: "",
                        loanTermYears = snapshot.getString("loanTermYears") ?: "",
                        rateType = snapshot.getString("rateType") ?: "",
                        existingFirstMortgageBalance = snapshot.getString("existingFirstMortgageBalance") ?: "",
                        estimatedHomeEquity = snapshot.getString("estimatedHomeEquity") ?: "",
                        requestedCreditLimit = snapshot.getString("requestedCreditLimit") ?: "",
                        drawPeriodYears = snapshot.getString("drawPeriodYears") ?: "",

                        purchasePrice = snapshot.getString("purchasePrice") ?: "",
                        estimatedHomeValue = snapshot.getString("estimatedHomeValue") ?: "",
                        propertyAddress = snapshot.getString("propertyAddress") ?: "",
                        propertyType = snapshot.getString("propertyType") ?: "",
                        occupancyType = snapshot.getString("occupancyType") ?: "",
                        existingMortgageLender = snapshot.getString("existingMortgageLender") ?: "",
                        berRating = snapshot.getString("berRating") ?: snapshot.getString("ber") ?: "",

                        isPassportUploaded = snapshot.getBoolean("isPassportUploaded") ?: false,
                        isPayslipUploaded = snapshot.getBoolean("isPayslipUploaded") ?: false,
                        isBankStatementUploaded = snapshot.getBoolean("isBankStatementUploaded") ?: false,
                        isAddressProofUploaded = snapshot.getBoolean("isAddressProofUploaded") ?: false,

                        consentDataProcessing = snapshot.getBoolean("consent_dataProcessing") ?: false,
                        consentCreditCheck = snapshot.getBoolean("consent_creditCheck") ?: false,
                        consentValuation = snapshot.getBoolean("consent_valuation") ?: false,
                        consentAiAnalysis = snapshot.getBoolean("consent_aiAnalysis") ?: false,
                        consentTerms = snapshot.getBoolean("consent_terms") ?: false,
                        signature = snapshot.getString("signature") ?: "",
                        isApplicationSubmitted = snapshot.getBoolean("isApplicationSubmitted") ?: false,
                        status = snapshot.getString("status") ?: "Draft",
                        createdAt = snapshot.getTimestamp("createdAt"),
                        updatedAt = snapshot.getTimestamp("updatedAt"),
                        submittedAt = snapshot.getTimestamp("submittedAt")
                    )
                    trySend(appData)
                } else {
                    trySend(ApplicationData())
                }
            }

        awaitClose { listenerRegistration.remove() }
    }

    suspend fun saveDraft(uid: String, data: Map<String, Any?>) {
        val payload = HashMap(data)
        payload["status"] = "Draft"
        payload["updatedAt"] = Timestamp.now()
        db.collection("applications").document(uid).set(payload, SetOptions.merge()).await()

        try {
            val userDoc = db.collection("users").document(uid).get().await()
            val activeAppId = userDoc.getString("activeApplicationId")
            if (!activeAppId.isNullOrBlank() && activeAppId != uid) {
                db.collection("applications").document(activeAppId).set(payload, SetOptions.merge()).await()
            }
        } catch (_: Exception) {}
    }

    suspend fun saveUserUpdates(uid: String, userUpdates: Map<String, Any?>) {
        val payload = HashMap(userUpdates)
        payload["updatedAt"] = Timestamp.now()
        db.collection("users").document(uid).set(payload, SetOptions.merge()).await()
    }

    suspend fun submitApplication(uid: String, data: Map<String, Any?>) {
        val now = Timestamp.now()
        val payload = HashMap(data)
        payload["isApplicationSubmitted"] = true
        payload["status"] = "Applied"
        payload["submittedAt"] = now
        payload["updatedAt"] = now
        db.collection("applications").document(uid).set(payload, SetOptions.merge()).await()

        try {
            val userDoc = db.collection("users").document(uid).get().await()
            val activeAppId = userDoc.getString("activeApplicationId")
            if (!activeAppId.isNullOrBlank() && activeAppId != uid) {
                db.collection("applications").document(activeAppId).set(payload, SetOptions.merge()).await()
            }
        } catch (_: Exception) {}

        val userUpdate = hashMapOf<String, Any?>(
            "applicationStatus" to "Applied",
            "updatedAt" to now
        )
        db.collection("users").document(uid).set(userUpdate, SetOptions.merge()).await()
    }
}
