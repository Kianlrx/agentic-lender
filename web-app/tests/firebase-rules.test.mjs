import { readFile } from 'node:fs/promises';
import { after, before, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp,
  setDoc, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import { getBytes, ref, uploadBytes } from 'firebase/storage';

let env;
const projectId = 'demo-agentic-lender';
const app = (db, id) => doc(db, 'applications', id);
const assessment = (db, id) => doc(db, 'applications', id, 'aiAssessments', 'assessment');
const dbFor = (uid, role) => env.authenticatedContext(uid, role ? { role } : {}).firestore();
const application = (uid) => ({
  borrower: 'Test Applicant', applicantEmail: 'applicant@example.test', phone: '',
  location: '', loanRequested: '100000', status: 'Applied', createdBy: uid,
  timestamp: serverTimestamp(),
});
const decision = (uid) => ({
  status: 'Approved',
  underwriterDecision: { decision: 'approved', decidedBy: uid, decidedAt: serverTimestamp() },
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId,
    firestore: { rules: await readFile(new URL('../../firebase/firestore.rules', import.meta.url), 'utf8') },
    storage: { rules: await readFile(new URL('../../firebase/storage.rules', import.meta.url), 'utf8') },
  });
  await env.clearFirestore();
  await env.clearStorage();
  await env.withSecurityRulesDisabled(async (admin) => {
    const db = admin.firestore();
    for (const [id, brokerUid] of [['assigned-a', 'broker-a'], ['assigned-b', 'broker-b']]) {
      await setDoc(app(db, id), { ...application('applicant'), brokerUid });
      await setDoc(assessment(db, id), { result: 'test' });
    }
    await setDoc(app(db, 'unassigned'), application('applicant'));
    await setDoc(app(db, 'decision'), application('applicant'));
  });
});

after(async () => { await env?.cleanup(); });

test('applicants can submit, but cannot read their submission or assign a broker', async () => {
  const db = dbFor('applicant');
  await assertSucceeds(setDoc(app(db, 'web-submission'), application('applicant')));
  await assertFails(getDoc(app(db, 'web-submission')));
  await assertFails(getDocs(collection(db, 'applications')));
  await assertFails(getDoc(assessment(db, 'assigned-a')));
  await assertFails(updateDoc(app(db, 'web-submission'), { phone: '123' }));
  await assertFails(deleteDoc(app(db, 'web-submission')));
  await assertFails(setDoc(app(db, 'forged-owner'), application('other')));
  await assertFails(setDoc(app(db, 'forged-assignment'), { ...application('applicant'), brokerUid: 'broker-a' }));
  await assertFails(setDoc(app(db, 'forged-analysis'), { ...application('applicant'), aiAssessment: {} }));
  await assertFails(setDoc(app(env.unauthenticatedContext().firestore(), 'anonymous'), application('applicant')));
});

test('broker queries, direct reads and assessments require an assignment', async () => {
  const db = dbFor('broker-a', 'broker');
  await assertSucceeds(getDoc(app(db, 'assigned-a')));
  await assertSucceeds(getDoc(assessment(db, 'assigned-a')));
  await assertSucceeds(getDocs(query(collection(db, 'applications'), where('brokerUid', '==', 'broker-a'))));
  await assertFails(getDocs(collection(db, 'applications')));
  await assertFails(getDoc(app(db, 'assigned-b')));
  await assertFails(getDoc(app(db, 'unassigned')));
  await assertFails(getDoc(assessment(db, 'assigned-b')));
  await assertFails(updateDoc(app(db, 'assigned-a'), decision('broker-a')));
  await assertFails(setDoc(app(db, 'staff-created'), application('broker-a')));
});

test('underwriters can read every application and record one valid decision', async () => {
  const db = dbFor('underwriter', 'underwriter');
  await assertSucceeds(getDocs(collection(db, 'applications')));
  await assertSucceeds(getDoc(assessment(db, 'assigned-b')));
  await assertFails(setDoc(assessment(db, 'assigned-a'), { result: 'forged' }));
  await assertFails(updateDoc(app(db, 'decision'), { ...decision('underwriter'), brokerUid: 'broker-a' }));
  await assertFails(updateDoc(app(db, 'decision'), decision('other')));
  await assertSucceeds(updateDoc(app(db, 'decision'), decision('underwriter')));
  await assertFails(updateDoc(app(db, 'decision'), { status: 'Applied' }));
  await assertFails(deleteDoc(app(db, 'decision')));
});

test('mobile submission replaces the private draft with a receipt in one write batch', async () => {
  const applicant = env.authenticatedContext('mobile-applicant');
  const db = applicant.firestore();
  const storage = applicant.storage();
  const draft = doc(db, 'applicationDrafts', 'mobile-applicant');
  const submitted = app(db, 'mobile-mobile-applicant');
  const storageFolder = 'mortgageApplications/mobile-applicant/mobile-mobile-applicant/';
  const attachment = ref(storage, storageFolder + 'document.pdf');
  const pdf = new Uint8Array([37, 80, 68, 70]);
  const metadata = { contentType: 'application/pdf' };
  await assertFails(uploadBytes(attachment, pdf, metadata));
  await assertSucceeds(setDoc(draft, { firstName: 'Test' }));
  await assertSucceeds(uploadBytes(attachment, pdf, metadata));
  await assertFails(getDoc(doc(dbFor('other'), draft.path)));
  const record = {
    ...application('mobile-applicant'),
    mobileData: { firstName: 'Test' },
    documents: [{ storagePath: attachment.fullPath }],
  };
  await assertFails(setDoc(submitted, record));
  const batch = writeBatch(db);
  batch.set(submitted, record);
  batch.set(draft, { status: 'Applied', isApplicationSubmitted: true, submittedAt: serverTimestamp() });
  await assertSucceeds(batch.commit());
  await assertSucceeds(getDoc(draft));
  await assertFails(getDoc(submitted));
  await assertFails(updateDoc(draft, { firstName: 'Changed' }));
  await assertFails(uploadBytes(ref(storage, storageFolder + 'late.pdf'), pdf, metadata));
  const staff = env.authenticatedContext('underwriter', { role: 'underwriter' });
  await assertSucceeds(getBytes(ref(staff.storage(), attachment.fullPath)));
});

test('supporting files follow the application assignment and allow create-only uploads', async () => {
  const path = 'mortgageApplications/applicant/assigned-a/test.pdf';
  const fileFor = (uid, role) => ref(env.authenticatedContext(uid, role ? { role } : {}).storage(), path);
  const pdf = new Uint8Array([37, 80, 68, 70]);
  const metadata = { contentType: 'application/pdf' };
  const ownerFile = fileFor('applicant');
  await assertFails(uploadBytes(fileFor('other'), pdf, metadata));
  await assertFails(uploadBytes(ownerFile, pdf, { contentType: 'text/plain' }));
  await assertSucceeds(uploadBytes(ownerFile, pdf, metadata));
  await assertFails(uploadBytes(ownerFile, pdf, metadata));
  await assertFails(getBytes(ownerFile));
  await assertSucceeds(getBytes(fileFor('broker-a', 'broker')));
  await assertFails(getBytes(fileFor('broker-b', 'broker')));
  await assertSucceeds(getBytes(fileFor('underwriter', 'underwriter')));
  await env.withSecurityRulesDisabled(async (admin) => {
    await updateDoc(app(admin.firestore(), 'assigned-a'), { brokerUid: 'broker-b' });
  });
  await assertFails(getBytes(fileFor('broker-a', 'broker')));
  await assertSucceeds(getBytes(fileFor('broker-b', 'broker')));
});
