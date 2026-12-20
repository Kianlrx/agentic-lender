// Watches Firebase for approved applications and mints each one on the local blockchain.
const admin = require("firebase-admin"); //logs in to Firebase as the whole project
const path = require("path");
const os = require("os");
const hre = require("hardhat");
const { toPropertyHash } = require("./propertyHash");
const { toWholeNumber, readLoanAmount } = require("./readNumber");

// the key file lives outside the repo, FIREBASE_KEY_PATH can override the default spot
const KEY_PATH = process.env.FIREBASE_KEY_PATH || path.join(os.homedir(), "dev", "keys", "benchodlender-service-account.json");
const CONTRACT_ADDRESS = process.env.LOAN_NOTE_ADDRESS;
const BANK_NAME = "Agentic Lender Bank";

// terminal colour codes, every message ends with COLOUR_RESET so the colour does not leak
const COLOUR_GREEN = "\x1b[32m";
const COLOUR_YELLOW = "\x1b[33m";
const COLOUR_RED = "\x1b[31m";
const COLOUR_DIM_GREY = "\x1b[90m";
const COLOUR_RESET = "\x1b[0m";
const ACTIVE_LOAN_REASON = "Property already has an active loan"; //the contract's own wording

// printResult prints a coloured message after a blank line, so each application stands out.
function printResult(colour, message) {
  console.log("\n" + colour + message + COLOUR_RESET);
}

// logs in with the service account key and returns the database.
function connectToFirebase() {
  admin.initializeApp({ credential: admin.credential.cert(require(KEY_PATH)) });
  return admin.firestore();
}

// this function is true when the application has no ledger result or ledger error saved yet.
function isReadyToMint(application) {
  return application.ledger === undefined && application.ledgerError === undefined;
}

// readFormData returns the form fields, from the web form, the new mobile layout or the old mobile layout.
function readFormData(application) {
  return application.applicationData || application.mobileData || application;
}

// readLoanTermYears returns the term in whole years, mortgages and home equity loans use the same field.
function readLoanTermYears(application) {
  return toWholeNumber(readFormData(application).loanTermYears);
}

// readPropertyText returns the Eircode or property address, from the web form or the mobile app layout.
function readPropertyText(application) {
  const formData = readFormData(application);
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
  if (readLoanAmount(readFormData(application)) === 0 || readLoanTermYears(application) === 0) {
    return "Loan amount or term is missing";
  }
  return null;
}

// toMintArguments turns a firestore application into the 10 mintLoan inputs, in contract order.
function toMintArguments(applicationId, application) {
  const formData = readFormData(application);
  return [
    applicationId,
    application.createdBy || application.borrowerUid,
    application.underwriterDecision.decidedBy,
    BANK_NAME,
    toPropertyHash(readPropertyText(application)), //hash of the cleaned Eircode, no address goes on the chain
    readLoanAmount(formData), //whole euro
    readLoanTermYears(application) * 12, //years to months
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
    printResult(COLOUR_YELLOW, "Skipped application " + document.id + ": " + reason + ", so nothing was put on the blockchain.");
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
    const shortHash = transaction.hash.slice(0, 10); //first 10 characters are enough to recognise it
    printResult(COLOUR_GREEN, "Done: application " + document.id + " is now loan #" + loanId + " on the blockchain (transaction " + shortHash + ").");
  } catch (error) {
    const rejection = error.reason || error.message;
    await document.ref.update({ ledgerError: rejection });
    const plainReason = rejection.includes(ACTIVE_LOAN_REASON) ? "This property already has an active loan" : rejection;
    printResult(COLOUR_RED, "Blockchain refused application " + document.id + ": " + plainReason + ". Nothing was recorded.");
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
  console.log(COLOUR_DIM_GREY + "Watching for approved applications. Waiting for an underwriter to approve one." + COLOUR_RESET);

  database.collection("applications").where("status", "==", "Approved").onSnapshot(
    (snapshot) => {
      snapshot.docChanges().forEach((change) => {
        if (change.type === "removed") return;
        const application = change.doc.data();
        if (!isReadyToMint(application)) return;
        queue = queue.then(() => mintApplication(loanNote, change.doc));
      });
    },
    (error) => console.error(COLOUR_RED + "Firebase listener failed: " + error.message + COLOUR_RESET)
  );
}

main().catch((error) => {
  console.error(COLOUR_RED + (error.stack || error) + COLOUR_RESET);
  process.exitCode = 1;
});
