package com.example.agenticlender.data

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ApplicationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun getApplicationStream(uid: String): Flow<ApplicationData> = callbackFlow {
        val listenerRegistration = db.collection("applicationDrafts").document(uid)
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
        db.collection("applicationDrafts").document(uid).set(payload, SetOptions.merge()).await()
    }

    suspend fun saveUserUpdates(uid: String, userUpdates: Map<String, Any?>) {
        val payload = HashMap(userUpdates)
        payload["updatedAt"] = Timestamp.now()
        db.collection("users").document(uid).set(payload, SetOptions.merge()).await()
    }

    suspend fun submitApplication(uid: String, data: Map<String, Any?>) {
        val draft = db.collection("applicationDrafts").document(uid)
        val application = db.collection("applications").document("mobile-$uid")
        val user = db.collection("users").document(uid)
        db.runTransaction<Unit> { transaction ->
            val saved = transaction.get(draft)
            if (saved.getBoolean("isApplicationSubmitted") == true) return@runTransaction
            check(saved.exists()) { "Start your application before submitting." }

            val form = saved.data.orEmpty() + data
            val attachments = (form["attachments"] as? Map<*, *>)?.values.orEmpty().toList()
            val isHeloc = form["applicationType"] == "HELOC"
            val timestamp = FieldValue.serverTimestamp()
            transaction.set(application, mapOf(
                "borrower" to listOf(form["firstName"], form["lastName"]).filterIsInstance<String>().joinToString(" "),
                "applicantEmail" to (form["email"] as? String).orEmpty(),
                "phone" to (form["phone"] as? String).orEmpty(),
                "location" to (form["propertyAddress"] as? String).orEmpty(),
                "loanRequested" to (form[if (isHeloc) "requestedCreditLimit" else "loanAmount"] as? String).orEmpty(),
                "status" to "Applied",
                "timestamp" to timestamp,
                "createdBy" to uid,
                "mobileData" to form.minus(listOf("attachments", "status", "isApplicationSubmitted")),
                "consent" to mapOf("aiAnalysis" to (form["consent_aiAnalysis"] == true)),
                "documents" to attachments
            ))
            transaction.set(draft, mapOf(
                "isApplicationSubmitted" to true,
                "status" to "Applied",
                "submittedAt" to timestamp
            ))
            transaction.set(user, mapOf(
                "activeApplicationId" to application.id,
                "applicationStatus" to "Applied",
                "updatedAt" to timestamp
            ), SetOptions.merge())
        }.await()
    }

    suspend fun uploadAttachment(
        uid: String,
        uri: Uri,
        documentId: String,
        title: String,
        fileName: String,
        contentType: String
    ): Map<String, Any> {
        val storagePath = "mortgageApplications/$uid/mobile-$uid/${UUID.randomUUID()}"
        val file = FirebaseStorage.getInstance().reference.child(storagePath)
        val upload = file.putFile(uri, StorageMetadata.Builder().setContentType(contentType).build()).await()
        val attachment = mapOf(
            "title" to title,
            "fileName" to fileName,
            "fileSize" to upload.totalByteCount,
            "fileType" to contentType,
            "storagePath" to storagePath
        )
        val draftUpdates = mutableMapOf<String, Any?>("attachments" to mapOf(documentId to attachment))
        val flag = when (documentId) {
            "passport" -> "isPassportUploaded"
            "payslips" -> "isPayslipUploaded"
            "bank_statements" -> "isBankStatementUploaded"
            "utility_bill", "address_proof" -> "isAddressProofUploaded"
            else -> null
        }
        if (flag != null) draftUpdates[flag] = true
        saveDraft(uid, draftUpdates)
        return attachment
    }
}
