// Reads numbers typed as text, such as "€250,000" or "30 years", and gives whole numbers for the contract.

// toWholeNumber keeps only the digits and the decimal point, then rounds. it returns 0 when no number is left.
function toWholeNumber(text) {
  const cleanText = String(text ?? "").replace(/[^0-9.]/g, ""); //"€250,000" becomes "250000"
  return Math.round(Number(cleanText)) || 0; //text like "1.2.3" is not a number, so it also gives 0
}

// readLoanAmount returns the amount in whole euro. a home equity loan (HELOC) keeps it in requestedCreditLimit.
function readLoanAmount(formData) {
  const isHomeEquityLoan = formData.applicationType === "HELOC";
  return toWholeNumber(isHomeEquityLoan ? formData.requestedCreditLimit : formData.loanAmount); //an old mortgage amount can stay saved on a HELOC
}

module.exports = { toWholeNumber, readLoanAmount };
