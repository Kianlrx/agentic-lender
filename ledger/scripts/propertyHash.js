// Turns an Eircode or property address into the keccak256 hash that the contract stores, so no address goes on the chain.
const ethers = require("ethers");

// toPropertyHash removes spaces, makes letters capitals and returns the 0x hash, or null when no text is left.
function toPropertyHash(propertyText) {
  if (!propertyText) {
    return null;
  }
  const cleanText = String(propertyText).replace(/\s/g, "").toUpperCase(); //"d02 x285" and "D02X285" become the same text
  if (cleanText.length === 0) {
    return null;
  }
  return ethers.keccak256(ethers.toUtf8Bytes(cleanText));
}

module.exports = { toPropertyHash };
