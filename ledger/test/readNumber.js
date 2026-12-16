const { expect } = require("chai");
const { toWholeNumber, readLoanAmount } = require("../scripts/readNumber");

// tests for toWholeNumber: amounts and terms typed as text must become whole numbers.
describe("toWholeNumber", function () {
  // commas and the euro sign must not stop the amount from being read.
  it("reads an amount typed with commas or a euro sign", function () {
    expect(toWholeNumber("250,000")).to.equal(250000);
    expect(toWholeNumber("€250,000")).to.equal(250000);
  });

  // the word after the number must be ignored.
  it("reads a term typed with the word years", function () {
    expect(toWholeNumber("30 years")).to.equal(30);
  });

  // the web form can send plain numbers, these must stay the same.
  it("keeps a plain number as it is", function () {
    expect(toWholeNumber("250000")).to.equal(250000);
    expect(toWholeNumber(250000)).to.equal(250000);
  });

  // the contract only takes whole euro, so cents are rounded.
  it("rounds to the nearest whole number", function () {
    expect(toWholeNumber("250,000.60")).to.equal(250001);
  });

  // text with no readable number gives 0, which the watcher treats as missing.
  it("gives 0 for empty, missing or unreadable text", function () {
    expect(toWholeNumber("")).to.equal(0);
    expect(toWholeNumber(undefined)).to.equal(0);
    expect(toWholeNumber("years")).to.equal(0);
    expect(toWholeNumber("1.2.3")).to.equal(0);
  });
});

// tests for readLoanAmount: each loan type must use its own amount field.
describe("readLoanAmount", function () {
  // an old mortgage amount left on a home equity loan must never reach the contract.
  it("uses the credit limit for a home equity loan when both amounts are filled in", function () {
    const formData = { applicationType: "HELOC", loanAmount: "250,000", requestedCreditLimit: "50,000" };
    expect(readLoanAmount(formData)).to.equal(50000);
  });

  // an old credit limit left on a mortgage must be ignored too.
  it("uses the loan amount for a mortgage when both amounts are filled in", function () {
    const formData = { applicationType: "Mortgage", loanAmount: "250,000", requestedCreditLimit: "50,000" };
    expect(readLoanAmount(formData)).to.equal(250000);
  });

  // a home equity loan with no credit limit is missing its amount, so the watcher skips it.
  it("gives 0 for a home equity loan with no credit limit", function () {
    expect(readLoanAmount({ applicationType: "HELOC", loanAmount: "250,000", requestedCreditLimit: "" })).to.equal(0);
  });
});
