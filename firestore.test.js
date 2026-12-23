const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  serverTimestamp,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'demo-no-project',
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

const validBook = (uid) => ({
  userId: uid,
  bookName: 'গীতাঞ্জলি',
  durationMinutes: 30,
  author: 'রবীন্দ্রনাথ ঠাকুর',
  totalPages: 200,
  readPages: 45,
  sortOrder: 0,
  localCreatedAtMs: 1730000000000,
  localUpdatedAtMs: 1730000000000,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
});

const validSession = (uid) => ({
  userId: uid,
  localDateKey: '2026-12-23',
  startedAtMs: 1730000000000,
  endedAtMs: 1730001800000,
  totalReadMs: 1800000,
  completedCount: 1,
  totalCount: 1,
  items: [
    {
      bookName: 'গীতাঞ্জলি',
      plannedMinutes: 30,
      actualReadMs: 1800000,
      extensionsUsed: 0,
      completed: true,
    },
  ],
  createdAt: serverTimestamp(),
});

const validTask = (uid) => ({
  userId: uid,
  name: 'প্রাতঃ মন্ত্র জপ',
  category: 'MANTRA',
  durationMinutes: 20,
  timerEnabled: true,
  reminderEnabled: true,
  reminderHour: 6,
  reminderMinute: 30,
  mantraName: 'হরে কৃষ্ণ',
  malaType: 108,
  malaCount: 3,
  sortOrder: 0,
  localCreatedAtMs: 1730000001000,
  localUpdatedAtMs: 1730000001000,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
});

const validCompletion = (uid) => ({
  userId: uid,
  taskName: 'প্রাতঃ মন্ত্র জপ',
  category: 'MANTRA',
  localDateKey: '2026-12-23',
  completedAtMs: 1730000500000,
  durationMs: 1200000,
  japaCount: 324,
  malaType: 108,
  malaCount: 3,
  createdAt: serverTimestamp(),
});

const validPreferences = (uid) => ({
  userId: uid,
  alarmSoundEnabled: true,
  alarmToneTitle: 'ছোট নোটিফিকেশন টোন',
  vibrationEnabled: true,
  autoAdvanceEnabled: true,
  autoAdvanceSeconds: 60,
  themeMode: 'LIGHT',
  fontScale: 'MEDIUM',
  taskRemindersEnabled: true,
  createdAt: serverTimestamp(),
  updatedAt: serverTimestamp(),
});

test('unauthenticated users cannot read or write any collection', async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(getDoc(doc(db, 'users/alice/books/b_1')));
  await assertFails(setDoc(doc(db, 'users/alice/books/b_1'), validBook('alice')));
  await assertFails(getDocs(collection(db, 'users/alice/tasks')));
  await assertFails(setDoc(doc(db, 'users/alice/preferences/app'), validPreferences('alice')));
});

test('owner can create, read, list, update, and delete books', async () => {
  const db = testEnv.authenticatedContext('alice').firestore();
  const ref = doc(db, 'users/alice/books/b_1730000000000');
  await assertSucceeds(setDoc(ref, validBook('alice')));
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(db, 'users/alice/books')));
  await assertSucceeds(
    updateDoc(ref, {
      readPages: 60,
      localUpdatedAtMs: 1730000005000,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    updateDoc(ref, {
      localCreatedAtMs: 999,
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(deleteDoc(ref));
});

test('owner can create and list sessions, tasks, completions, and preferences', async () => {
  const db = testEnv.authenticatedContext('alice').firestore();
  await assertSucceeds(setDoc(doc(db, 'users/alice/sessions/s_1730000000000'), validSession('alice')));
  await assertSucceeds(getDocs(collection(db, 'users/alice/sessions')));

  await assertSucceeds(setDoc(doc(db, 'users/alice/tasks/t_1730000001000'), validTask('alice')));
  await assertSucceeds(getDocs(collection(db, 'users/alice/tasks')));

  await assertSucceeds(setDoc(doc(db, 'users/alice/taskCompletions/c_1730000500000'), validCompletion('alice')));
  await assertSucceeds(getDocs(collection(db, 'users/alice/taskCompletions')));

  await assertSucceeds(setDoc(doc(db, 'users/alice/preferences/app'), validPreferences('alice')));
  await assertSucceeds(
    updateDoc(doc(db, 'users/alice/preferences/app'), {
      themeMode: 'DARK',
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(setDoc(doc(db, 'users/alice/preferences/other'), validPreferences('alice')));
});

test('cross-user access is strictly denied across subcollections', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore();
  const bobDb = testEnv.authenticatedContext('bob').firestore();
  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice/books/b_1'), validBook('alice')));
  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice/tasks/t_1'), validTask('alice')));
  await assertFails(getDoc(doc(bobDb, 'users/alice/books/b_1')));
  await assertFails(getDocs(collection(bobDb, 'users/alice/books')));
  await assertFails(deleteDoc(doc(bobDb, 'users/alice/books/b_1')));
  await assertFails(getDocs(collection(bobDb, 'users/alice/tasks')));
  await assertFails(setDoc(doc(bobDb, 'users/alice/tasks/t_2'), validTask('bob')));
});

test('invalid payloads, extra id fields, and bad malaType are rejected', async () => {
  const db = testEnv.authenticatedContext('alice').firestore();
  await assertFails(
    setDoc(doc(db, 'users/alice/books/b_bad'), {
      ...validBook('alice'),
      id: 'b_bad',
    })
  );
  await assertFails(
    setDoc(doc(db, 'users/alice/tasks/t_bad'), {
      ...validTask('alice'),
      malaType: 54,
    })
  );
  await assertSucceeds(
    setDoc(doc(db, 'users/alice/tasks/t_big_mala'), {
      ...validTask('alice'),
      malaType: 1008,
      malaCount: 3,
    })
  );
});
