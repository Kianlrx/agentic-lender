import { initializeApp } from "firebase/app";
import { connectAuthEmulator, getAuth } from "firebase/auth";
import { connectFirestoreEmulator, getFirestore } from "firebase/firestore";

const firebaseConfig = {
  apiKey: "AIzaSyA6X3j5LVixUbSHkbIAs__QswXcATcDlgU",
  authDomain: "benchodlender.firebaseapp.com",
  projectId: "benchodlender",
  storageBucket: "benchodlender.firebasestorage.app",
  messagingSenderId: "138057350474",
  appId: "1:138057350474:web:f7543fc475148d322a55b3",
  measurementId: "G-41LCTQW4YB"
};

export const localRoles = import.meta.env.DEV && import.meta.env.MODE === 'roles';
const demoConfig = {
  projectId: 'demo-agentic-lender',
  apiKey: 'demo-agentic-lender',
  appId: 'demo-agentic-lender'
};

export const firebaseApp = initializeApp(localRoles ? demoConfig : firebaseConfig);
export const auth = getAuth(firebaseApp);
export const db = getFirestore(firebaseApp);
const emulator = 'http://127.0.0.1:9099';
if (localRoles) {
  connectAuthEmulator(auth, emulator, { disableWarnings: true });
  connectFirestoreEmulator(db, '127.0.0.1', 8080);
}

export async function provisionTestRole(user, role) {
  if (!localRoles || !['applicant', 'broker', 'underwriter'].includes(role)) {
    throw new Error('Role selection requires the local Firebase emulators.');
  }
  const response = await fetch(emulator + '/identitytoolkit.googleapis.com/v1/projects/demo-agentic-lender/accounts:update', {
    method: 'POST',
    headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify({ localId: user.uid, customAttributes: JSON.stringify({ role }) })
  });
  if (!response.ok || (await user.getIdTokenResult(true)).claims.role !== role) {
    throw new Error('Could not assign the test role. Check the local Auth emulator.');
  }
}

export async function findTestBroker(email) {
  if (!localRoles) throw new Error('Requires local role testing.');
  const response = await fetch(emulator + '/identitytoolkit.googleapis.com/v1/projects/demo-agentic-lender/accounts:lookup', {
    method: 'POST',
    headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: [email.trim()] })
  });
  const broker = (await response.json()).users?.[0];
  if (!broker || JSON.parse(broker.customAttributes || '{}').role !== 'broker') {
    throw new Error('Enter the email of a registered test broker.');
  }
  return broker.localId;
}
