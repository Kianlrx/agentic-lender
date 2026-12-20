package com.example.agenticlender.data

import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// Repository class that handles talking to Cloud Firestore (the database).
// It fetches live updates, saves draft forms, records uploaded document metadata, and submits applications.
class ApplicationRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    // Converts a Firestore document snapshot into Kotlin ApplicationData object
    private fun mapSnapshotToApplicationData(snapshot: DocumentSnapshot): ApplicationData {
        val consentMap = snapshot.get("consent") as? Map<*, *>

        return ApplicationData(
            // Personal Details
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

            // Employment & Income
            employerName = snapshot.getString("employerName") ?: "",
            jobTitle = snapshot.getString("jobTitle") ?: "",
            employmentType = snapshot.getString("employmentType") ?: "",
            yearsAtEmployer = snapshot.getString("yearsAtEmployer") ?: "",
            grossAnnualIncome = snapshot.getString("grossAnnualIncome") ?: "",
            additionalIncome = snapshot.getString("additionalIncome") ?: "",
            netMonthlyIncome = snapshot.getString("netMonthlyIncome") ?: "",

            // Debts & Commitments
            creditCardLimit = snapshot.getString("creditCardLimit") ?: "",
            existingLoanRepayment = snapshot.getString("existingLoanRepayment") ?: "",
            rentOrMortgage = snapshot.getString("rentOrMortgage") ?: "",
            otherMonthlyCommitments = snapshot.getString("otherMonthlyCommitments") ?: "",

            // Deposit & Assets
            depositAmount = snapshot.getString("depositAmount") ?: "",
            depositSource = snapshot.getString("depositSource") ?: "",
            assetsValue = snapshot.getString("assetsValue") ?: "",
            primaryBank = snapshot.getString("primaryBank") ?: "",

            // Loan Request
            applicationType = snapshot.getString("applicationType") ?: "Mortgage",
            loanAmount = snapshot.getString("loanAmount") ?: "",
            loanPurpose = snapshot.getString("loanPurpose") ?: "",
            loanTermYears = snapshot.getString("loanTermYears") ?: "",
            rateType = snapshot.getString("rateType") ?: "",
            existingFirstMortgageBalance = snapshot.getString("existingFirstMortgageBalance") ?: "",
            estimatedHomeEquity = snapshot.getString("estimatedHomeEquity") ?: "",
            requestedCreditLimit = snapshot.getString("requestedCreditLimit") ?: "",
            drawPeriodYears = snapshot.getString("drawPeriodYears") ?: "",

            // Property Details
            purchasePrice = snapshot.getString("purchasePrice") ?: "",
            estimatedHomeValue = snapshot.getString("estimatedHomeValue") ?: "",
            propertyAddress = snapshot.getString("propertyAddress") ?: "",
            eircode = snapshot.getString("eircode") ?: snapshot.getString("propertyEircode") ?: "",
            propertyType = snapshot.getString("propertyType") ?: "",
            occupancyType = snapshot.getString("occupancyType") ?: "",
            existingMortgageLender = snapshot.getString("existingMortgageLender") ?: "",
            berRating = snapshot.getString("berRating") ?: snapshot.getString("ber") ?: "",

            // Document Upload Flags
            isPassportUploaded = snapshot.getBoolean("isPassportUploaded") ?: false,
            isPayslipUploaded = snapshot.getBoolean("isPayslipUploaded") ?: false,
            isBankStatementUploaded = snapshot.getBoolean("isBankStatementUploaded") ?: false,
            isAddressProofUploaded = snapshot.getBoolean("isAddressProofUploaded") ?: false,

            // Legal Consents & Checkboxes (checks multiple possible field names for backwards compatibility)
            consentDataProcessing = snapshot.getBoolean("consent_dataProcessing")
                ?: snapshot.getBoolean("consentDataProcessing")
                ?: (consentMap?.get("dataProcessing") as? Boolean)
                ?: false,
            consentCreditCheck = snapshot.getBoolean("consent_creditCheck")
                ?: snapshot.getBoolean("consentCreditCheck")
                ?: (consentMap?.get("creditCheck") as? Boolean)
                ?: false,
            consentValuation = snapshot.getBoolean("consent_valuation")
                ?: snapshot.getBoolean("consentValuation")
                ?: (consentMap?.get("terms") as? Boolean)
                ?: (consentMap?.get("valuation") as? Boolean)
                ?: false,
            consentAiAnalysis = snapshot.getBoolean("consent_aiAnalysis")
                ?: snapshot.getBoolean("consentAiAnalysis")
                ?: (consentMap?.get("aiAnalysis") as? Boolean)
                ?: false,
            consentTerms = snapshot.getBoolean("consent_terms")
                ?: snapshot.getBoolean("consentTerms")
                ?: (consentMap?.get("terms") as? Boolean)
                ?: false,

            // Status, Signature & Payment Receipts
            signature = snapshot.getString("signature") ?: "",
            isApplicationSubmitted = snapshot.getBoolean("isApplicationSubmitted") ?: false,
            status = snapshot.getString("status") ?: "Draft",
            fastTrackAppraisalPaid = snapshot.getBoolean("fastTrackAppraisalPaid") ?: false,
            fastTrackVerificationPaid = snapshot.getBoolean("fastTrackVerificationPaid") ?: false,
            fastTrackFeeAmount = snapshot.getDouble("fastTrackFeeAmount") ?: 0.0,
            fastTrackGateway = snapshot.getString("fastTrackGateway") ?: "",
            fastTrackTransactionId = snapshot.getString("fastTrackTransactionId") ?: "",
            fastTrackPaidAt = snapshot.getString("fastTrackPaidAt") ?: "",
            createdAt = snapshot.getTimestamp("createdAt"),
            updatedAt = snapshot.getTimestamp("updatedAt"),
            submittedAt = snapshot.getTimestamp("submittedAt")
        )
    }

    // Opens a live stream to Firestore that listens for application changes in real time.
    // Checks if the user has an active application document ID; if not, uses their User ID.
    fun getApplicationStream(uid: String): Flow<ApplicationData> = callbackFlow {
        var appListenerRegistration: ListenerRegistration? = null

        // Listen for updates on the user's main profile document
        val userListenerRegistration = db.collection("users").document(uid)
            .addSnapshotListener { userSnapshot, userError ->
                if (userError != null) {
                    close(userError)
                    return@addSnapshotListener
                }

                val activeAppId = userSnapshot?.getString("activeApplicationId") ?: uid
                val targetDocId = activeAppId.ifBlank { uid }

                // Stop listening to the old document if the user switched applications
                appListenerRegistration?.remove()
                // Listen to updates on the active application document
                appListenerRegistration = db.collection("applications").document(targetDocId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }

                        if (snapshot != null && snapshot.exists()) {
                            trySend(mapSnapshotToApplicationData(snapshot))
                        } else if (targetDocId != uid) {
                            // If the target doc wasn't found, fallback to checking applications/uid
                            db.collection("applications").document(uid).get()
                                .addOnSuccessListener { fallbackSnap ->
                                    if (fallbackSnap != null && fallbackSnap.exists()) {
                                        trySend(mapSnapshotToApplicationData(fallbackSnap))
                                    } else {
                                        trySend(ApplicationData())
                                    }
                                }
                                .addOnFailureListener {
                                    trySend(ApplicationData())
                                }
                        } else {
                            trySend(ApplicationData())
                        }
                    }
            }

        // Clean up snapshot listeners when the flow stops listening
        awaitClose {
            appListenerRegistration?.remove()
            userListenerRegistration.remove()
        }
    }

    // Helper function to build a structured consent map for Firestore
    private fun buildConsentMap(data: Map<String, Any?>): Map<String, Boolean> {
        val aiConsent = (data["consent_aiAnalysis"] as? Boolean)
            ?: (data["consentAiAnalysis"] as? Boolean)
            ?: false
        val dpConsent = (data["consent_dataProcessing"] as? Boolean)
            ?: (data["consentDataProcessing"] as? Boolean)
            ?: false
        val ccConsent = (data["consent_creditCheck"] as? Boolean)
            ?: (data["consentCreditCheck"] as? Boolean)
            ?: false
        val valConsent = (data["consent_valuation"] as? Boolean)
            ?: (data["consentValuation"] as? Boolean)
            ?: false
        val termsConsent = (data["consent_terms"] as? Boolean)
            ?: (data["consentTerms"] as? Boolean)
            ?: false

        return mapOf(
            "aiAnalysis" to aiConsent,
            "dataProcessing" to dpConsent,
            "creditCheck" to ccConsent,
            "valuation" to valConsent,
            "terms" to termsConsent
        )
    }

    // Saves draft changes into Firestore under applications/uid (and updates activeApplicationId if present)
    suspend fun saveDraft(uid: String, data: Map<String, Any?>) {
        val payload = HashMap(data)
        payload["status"] = "Draft"
        payload["updatedAt"] = Timestamp.now()
        payload["consent"] = buildConsentMap(data)

        db.collection("applications").document(uid).set(payload, SetOptions.merge()).await()

        try {
            val userDoc = db.collection("users").document(uid).get().await()
            val activeAppId = userDoc.getString("activeApplicationId")
            if (!activeAppId.isNullOrBlank() && activeAppId != uid) {
                db.collection("applications").document(activeAppId).set(payload, SetOptions.merge()).await()
            }
        } catch (_: Exception) {}
    }

    // Updates user profile information in users/uid
    suspend fun saveUserUpdates(uid: String, userUpdates: Map<String, Any?>) {
        val payload = HashMap(userUpdates)
        payload["updatedAt"] = Timestamp.now()
        db.collection("users").document(uid).set(payload, SetOptions.merge()).await()
    }

    // Saves info about an uploaded document (file name, type, date) into Firestore
    suspend fun saveDocumentMetadata(uid: String, docId: String, docData: Map<String, Any?>) {
        db.collection("users").document(uid).collection("documents").document(docId)
            .set(docData, SetOptions.merge()).await()
        db.collection("applications").document(uid).collection("documents").document(docId)
            .set(docData, SetOptions.merge()).await()

        try {
            val userDoc = db.collection("users").document(uid).get().await()
            val activeAppId = userDoc.getString("activeApplicationId")
            if (!activeAppId.isNullOrBlank() && activeAppId != uid) {
                db.collection("applications").document(activeAppId).collection("documents").document(docId)
                    .set(docData, SetOptions.merge()).await()
            }
        } catch (_: Exception) {}
    }

    // Submits the finished application. Sets status to "Applied" and populates extra fields
    // like borrower name, applicant email, and requested loan amount for external processing systems.
    suspend fun submitApplication(uid: String, data: Map<String, Any?>) {
        val now = Timestamp.now()
        val payload = HashMap(data)
        payload["isApplicationSubmitted"] = true
        payload["status"] = "Applied"
        payload["submittedAt"] = now
        payload["updatedAt"] = now
        payload["consent"] = buildConsentMap(data)

        val existingDoc = try {
            db.collection("applications").document(uid).get().await()
        } catch (_: Exception) { null }

        // Extra top-level fields for the backend AI engine, web portal, and admin dashboard
        val firstName = (data["firstName"] as? String ?: existingDoc?.getString("firstName")) ?: ""
        val lastName = (data["lastName"] as? String ?: existingDoc?.getString("lastName")) ?: ""
        val fullName = "$firstName $lastName".trim()
        if (fullName.isNotBlank()) payload["borrower"] = fullName

        val email = (data["email"] as? String ?: existingDoc?.getString("email")) ?: ""
        if (email.isNotBlank()) payload["applicantEmail"] = email

        val phone = (data["phone"] as? String ?: existingDoc?.getString("phone")) ?: ""
        if (phone.isNotBlank()) payload["phone"] = phone

        val loanReq = (data["loanAmount"] as? String ?: existingDoc?.getString("loanAmount") ?: "").ifBlank {
            (data["requestedCreditLimit"] as? String ?: existingDoc?.getString("requestedCreditLimit") ?: "")
        }
        if (loanReq.isNotBlank()) payload["loanRequested"] = loanReq
        payload["createdBy"] = uid

        // Save submission payload to primary application doc
        db.collection("applications").document(uid).set(payload, SetOptions.merge()).await()
        db.collection("applications").document("mobile-$uid").set(payload, SetOptions.merge()).await()

        // Sync to active application doc if linked
        try {
            val userDoc = db.collection("users").document(uid).get().await()
            val activeAppId = userDoc.getString("activeApplicationId")
            if (!activeAppId.isNullOrBlank() && (activeAppId != uid)) {
                db.collection("applications").document(activeAppId).set(payload, SetOptions.merge()).await()
            }
        } catch (_: Exception) {}

        // Update application status on the user's account document
        val userUpdate = hashMapOf<String, Any?>(
            "applicationStatus" to "Applied",
            "updatedAt" to now
        )
        db.collection("users").document(uid).set(userUpdate, SetOptions.merge()).await()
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


