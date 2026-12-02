// Watches Firebase for approved applications and mints each one on the local blockchain.
const admin = require("firebase-admin"); //logs in to Firebase as the whole project
const path = require("path");
const os = require("os");
const hre = require("hardhat");
const { toPropertyHash } = require("./propertyHash");

// the key file lives outside the repo, FIREBASE_KEY_PATH can override the default spot
const KEY_PATH = process.env.FIREBASE_KEY_PATH || path.join(os.homedir(), "dev", "keys", "benchodlender-service-account.json");
const CONTRACT_ADDRESS = process.env.LOAN_NOTE_ADDRESS;
const BANK_NAME = "Agentic Lender Bank";

// logs in with the service account key and returns the database.
function connectToFirebase() {
  admin.initializeApp({ credential: admin.credential.cert(require(KEY_PATH)) });
  return admin.firestore();
}

// this function is true when the application has no ledger result or ledger error saved yet.
function isReadyToMint(application) {
  return application.ledger === undefined && application.ledgerError === undefined;
}

// readPropertyText returns the Eircode or property address, from the web form or the mobile app layout.
function readPropertyText(application) {
  const formData = application.applicationData || application;
  return formData.eircode || formData.propertyAddress;
}

// findProblem returns a plain sentence when the application cannot be minted, otherwise null.
function findProblem(application) {
  if (!application.underwriterDecision || !application.underwriterDecision.decidedBy) {
    return "No underwriter recorded";
  }
  const aiAssessment = application.aiAssessment;
  if (!aiAssessment || !aiAssessment.aprBasisPoints) {
    return "AI engine gave no APR for this application";
  }
  if (!aiAssessment.assessment_hash) {
    return "AI engine gave no audit hash";
  }
  if (!toPropertyHash(readPropertyText(application))) {
    return "No property id on this application";
  }
  return null;
}

// toMintArguments turns a firestore application into the 10 mintLoan inputs, in contract order.
function toMintArguments(applicationId, application) {
  const formData = application.applicationData || application; //web form nests fields, mobile app keeps them at the top
  return [
    applicationId,
    application.createdBy || application.borrowerUid,
    application.underwriterDecision.decidedBy,
    BANK_NAME,
    toPropertyHash(readPropertyText(application)), //hash of the cleaned Eircode, no address goes on the chain
    Math.round(Number(formData.loanAmount)), //whole euro
    Number(formData.loanTermYears) * 12, //years to months
    application.aiAssessment.aprBasisPoints,
    formData.ber || "",
    "0x" + application.aiAssessment.assessment_hash, //sha-256 from the AI engine
  ];
}

// mintApplication mints one approved application and saves the result back on the same document.
async function mintApplication(loanNote, document) {
  const application = document.data();
  const reason = findProblem(application);
  if (reason) {
    await document.ref.update({ ledgerError: reason });
    console.log("Not minted: " + document.id + " - " + reason);
    return;
  }

  try {
    const transaction = await loanNote.mintLoan(...toMintArguments(document.id, application));
    await transaction.wait();
    const loanId = Number(await loanNote.loanCount()); //newest loan has the highest number
    await document.ref.update({
      ledger: {
        loanId: loanId,
        transactionHash: transaction.hash,
        mintedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
    });
    console.log("Minted loan #" + loanId + " for " + document.id);
  } catch (error) {
    const rejection = error.reason || error.message;
    await document.ref.update({ ledgerError: rejection });
    console.log("Rejected: " + document.id + " - " + rejection);
  }
}

// main listens for approved applications and mints them one at a time.
async function main() {
  if (!CONTRACT_ADDRESS) {
    throw new Error("Set LOAN_NOTE_ADDRESS to the address printed by scripts/deploy.js.");
  }

  const database = connectToFirebase();
  const [bank] = await hre.ethers.getSigners(); //account 0 is the bank
  const loanNote = await hre.ethers.getContractAt("LoanNote", CONTRACT_ADDRESS, bank);
  let queue = Promise.resolve(); //mints wait in line so loan numbers stay in order
  console.log("Watching for approved applications...");

  database.collection("applications").where("status", "==", "Approved").onSnapshot(
    (snapshot) => {
      snapshot.docChanges().forEach((change) => {
        if (change.type === "removed") return;
        const application = change.doc.data();
        if (!isReadyToMint(application)) return;
        queue = queue.then(() => mintApplication(loanNote, change.doc));
      });
    },
    (error) => console.error("Firebase listener failed:", error.message)
  );
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
