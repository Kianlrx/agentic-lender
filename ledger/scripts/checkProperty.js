// Looks up a property by Eircode and prints its hash, whether it has an active loan and the loan number.
// Usage: LOAN_NOTE_ADDRESS=0x... HARDHAT_NETWORK=localhost node scripts/checkProperty.js "D02 X285"
const hre = require("hardhat");
const { toPropertyHash } = require("./propertyHash");

const CONTRACT_ADDRESS = process.env.LOAN_NOTE_ADDRESS;

// main hashes the Eircode, reads the active loan number for that hash and prints the result.
async function main() {
  const eircode = process.argv[2];
  if (!CONTRACT_ADDRESS) {
    throw new Error("Set LOAN_NOTE_ADDRESS to the address printed by scripts/deploy.js.");
  }
  const propertyHash = toPropertyHash(eircode);
  if (!propertyHash) {
    throw new Error("Give an Eircode as the first argument, for example: node scripts/checkProperty.js \"D02 X285\"");
  }

  const loanNote = await hre.ethers.getContractAt("LoanNote", CONTRACT_ADDRESS);
  const loanNumber = await loanNote.activeLoanOnProperty(propertyHash); //0 means no active loan
  const hasActiveLoan = loanNumber !== 0n;

  console.log("Property hash:", propertyHash);
  console.log("Active loan exists:", hasActiveLoan);
  console.log("Loan number:", hasActiveLoan ? loanNumber.toString() : "none");
}

main().catch((error) => {
  console.error(error.message);
  process.exitCode = 1;
});
