// Firestore security rules tests. Run against the local emulator with `npm test`
// (see README.md). Every case states who acts and whether the rules must allow it.
import { after, before, beforeEach, describe, it } from 'node:test';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  arrayRemove, arrayUnion, collection, deleteDoc, doc, getDoc, getDocs, query, setDoc, setLogLevel, updateDoc, where,
} from 'firebase/firestore';

// RULES_FILE lets you run the suite against another rules file, e.g. an older version.
const RULES = readFileSync(
  process.env.RULES_FILE ?? fileURLToPath(new URL('../firestore.rules', import.meta.url)),
  'utf8',
);

// Denied writes are expected in many cases; keep the SDK from logging each one.
setLogLevel('silent');

const OWNER = { uid: 'owner-uid', email: 'owner@example.com' };
const STAFF = { uid: 'staff-uid', email: 'staff@example.com' };
const OTHER_STAFF = { uid: 'other-staff-uid', email: 'other@example.com' };
const STRANGER = { uid: 'stranger-uid', email: 'stranger@example.com' };

const SHOP_ID = 'SHOP_1';
const shopDoc = () => ({
  id: SHOP_ID,
  name: 'Corner Shop',
  currency: '$',
  ownerUid: OWNER.uid,
  ownerEmail: OWNER.email,
  collaborators: [STAFF.email, OTHER_STAFF.email],
  createdAt: 1700000000000,
  updatedAt: 1700000000000,
});

// The exact keys FirestoreService.toFirestoreMap() writes (Room schema v4+).
const productDoc = (overrides = {}) => ({
  id: 'PROD_1',
  code: '101',
  name: 'Rice 5kg',
  category: 'Grocery',
  purchasePriceMinor: 36000,
  salesPriceMinor: 42000,
  purchasePrice: 360.5,
  salesPrice: 420.25,
  quantity: 25,
  unit: 'kg',
  lowStockThreshold: 5,
  isDeleted: false,
  deletedAt: null,
  updatedAt: '1700000000000',
  ...overrides,
});

let env;
const db = (user) => env.authenticatedContext(user.uid, { email: user.email }).firestore();
const shopRef = (user) => doc(db(user), 'shops', SHOP_ID);
const productRef = (user, id = 'PROD_1') => doc(db(user), 'shops', SHOP_ID, 'products', id);

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-shopkeeper-rules',
    firestore: { rules: RULES },
  });
});

after(async () => {
  await env?.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await setDoc(doc(admin, 'shops', SHOP_ID), shopDoc());
    await setDoc(doc(admin, 'shops', SHOP_ID, 'products', 'PROD_1'), productDoc());
    await setDoc(doc(admin, 'shops', 'OTHER_SHOP'), {
      ...shopDoc(), id: 'OTHER_SHOP', ownerUid: 'someone-else', ownerEmail: 'someone@example.com', collaborators: [],
    });
  });
});

describe('finding your shops at sign-in (FirestoreService.findUserShops)', () => {
  it('owner can query shops by ownerUid', async () => {
    await assertSucceeds(getDocs(query(collection(db(OWNER), 'shops'), where('ownerUid', '==', OWNER.uid))));
  });

  it('staff can query shops whose collaborators contain their email', async () => {
    // Regression: extra guards in isCollaborator() made Firestore deny this query, so every
    // fresh sign-in was sent to "Setup Your Shop".
    const snap = await assertSucceeds(
      getDocs(query(collection(db(STAFF), 'shops'), where('collaborators', 'array-contains', STAFF.email))),
    );
    if (snap.size !== 1) throw new Error(`expected 1 shop, got ${snap.size}`);
  });

  it('nobody can list every shop', async () => {
    await assertFails(getDocs(collection(db(OWNER), 'shops')));
  });

  it("a user cannot query shops by someone else's email", async () => {
    await assertFails(
      getDocs(query(collection(db(STRANGER), 'shops'), where('collaborators', 'array-contains', STAFF.email))),
    );
  });

  it('a token without an email cannot query by collaborators', async () => {
    const noEmail = env.authenticatedContext('no-email-uid').firestore();
    await assertFails(
      getDocs(query(collection(noEmail, 'shops'), where('collaborators', 'array-contains', STAFF.email))),
    );
  });

  it('signed-out users cannot read shops', async () => {
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'shops', SHOP_ID)));
  });
});

describe('shop document', () => {
  it('owner and staff can read it; a stranger cannot', async () => {
    await assertSucceeds(getDoc(shopRef(OWNER)));
    await assertSucceeds(getDoc(shopRef(STAFF)));
    await assertFails(getDoc(shopRef(STRANGER)));
  });

  it('a signed-in user can create a shop they own', async () => {
    const ref = doc(db(STRANGER), 'shops', 'NEW_SHOP');
    await assertSucceeds(setDoc(ref, {
      ...shopDoc(), id: 'NEW_SHOP', ownerUid: STRANGER.uid, ownerEmail: STRANGER.email, collaborators: [],
    }));
  });

  it('nobody can create a shop owned by someone else', async () => {
    await assertFails(setDoc(doc(db(STRANGER), 'shops', 'NEW_SHOP'), { ...shopDoc(), id: 'NEW_SHOP' }));
  });

  it('a shop with unknown fields is rejected', async () => {
    const ref = doc(db(STRANGER), 'shops', 'NEW_SHOP');
    await assertFails(setDoc(ref, {
      ...shopDoc(), id: 'NEW_SHOP', ownerUid: STRANGER.uid, ownerEmail: STRANGER.email, plan: 'pro',
    }));
  });

  it('owner can rename the shop, change currency and manage staff', async () => {
    await assertSucceeds(updateDoc(shopRef(OWNER), { name: 'Renamed' }));
    await assertSucceeds(updateDoc(shopRef(OWNER), { currency: '৳' }));
    await assertSucceeds(updateDoc(shopRef(OWNER), { collaborators: arrayUnion('new@example.com') }));
    await assertSucceeds(updateDoc(shopRef(OWNER), { collaborators: arrayRemove(STAFF.email) }));
  });

  it('owner cannot hand the shop to someone else', async () => {
    await assertFails(updateDoc(shopRef(OWNER), { ownerUid: STRANGER.uid }));
    await assertFails(updateDoc(shopRef(OWNER), { ownerEmail: STRANGER.email }));
  });

  it('only the owner can delete the shop', async () => {
    await assertFails(deleteDoc(shopRef(STAFF)));
    await assertSucceeds(deleteDoc(shopRef(OWNER)));
  });
});

describe('staff leaving a shop (account deletion)', () => {
  it('staff can remove themselves', async () => {
    await assertSucceeds(updateDoc(shopRef(STAFF), { collaborators: arrayRemove(STAFF.email) }));
  });

  it('staff cannot remove another staff member', async () => {
    await assertFails(updateDoc(shopRef(STAFF), { collaborators: arrayRemove(OTHER_STAFF.email) }));
  });

  it('staff cannot add anyone', async () => {
    await assertFails(updateDoc(shopRef(STAFF), { collaborators: arrayUnion('friend@example.com') }));
  });

  it('staff cannot change anything else, even while leaving', async () => {
    await assertFails(updateDoc(shopRef(STAFF), { name: 'Mine now' }));
    await assertFails(updateDoc(shopRef(STAFF), { collaborators: arrayRemove(STAFF.email), name: 'Mine now' }));
  });

  it('a stranger cannot use the leave rule', async () => {
    await assertFails(updateDoc(shopRef(STRANGER), { collaborators: arrayRemove(STRANGER.email) }));
  });
});

describe('products', () => {
  it('owner and staff can read products; a stranger cannot', async () => {
    await assertSucceeds(getDoc(productRef(OWNER)));
    await assertSucceeds(getDocs(collection(db(STAFF), 'shops', SHOP_ID, 'products')));
    await assertFails(getDoc(productRef(STRANGER)));
  });

  it('owner and staff can write the full document the Android client sends', async () => {
    await assertSucceeds(setDoc(productRef(OWNER, 'PROD_2'), productDoc({ id: 'PROD_2', code: '102' })));
    await assertSucceeds(setDoc(productRef(STAFF, 'PROD_3'), productDoc({ id: 'PROD_3', code: '103' })));
  });

  it('oversold stock (merged sales from several phones) is accepted', async () => {
    await assertSucceeds(setDoc(productRef(STAFF), productDoc({ quantity: -1 })));
  });

  it('a soft delete (isDeleted + deletedAt) is accepted', async () => {
    await assertSucceeds(setDoc(productRef(STAFF), productDoc({ isDeleted: true, deletedAt: 1700000000001 })));
  });

  it('legacy documents with only major-unit prices are still accepted', async () => {
    const { purchasePriceMinor, salesPriceMinor, unit, lowStockThreshold, isDeleted, deletedAt, ...legacy } = productDoc();
    await assertSucceeds(setDoc(productRef(OWNER, 'LEGACY'), { ...legacy, id: 'LEGACY' }));
  });

  it('a stranger cannot create, update or delete products', async () => {
    await assertFails(setDoc(productRef(STRANGER, 'PROD_9'), productDoc({ id: 'PROD_9' })));
    await assertFails(updateDoc(productRef(STRANGER), { quantity: 0 }));
    await assertFails(deleteDoc(productRef(STRANGER)));
  });

  it('unknown fields are rejected', async () => {
    await assertFails(setDoc(productRef(OWNER), productDoc({ discount: 10 })));
  });

  it('a product without a selling price is rejected', async () => {
    const { salesPriceMinor, salesPrice, ...noSellingPrice } = productDoc();
    await assertFails(setDoc(productRef(OWNER), noSellingPrice));
  });

  it('invalid values are rejected', async () => {
    await assertFails(setDoc(productRef(OWNER), productDoc({ quantity: -1000001 })));
    await assertFails(setDoc(productRef(OWNER), productDoc({ quantity: 1000001 })));
    await assertFails(setDoc(productRef(OWNER), productDoc({ purchasePriceMinor: 1.5 })));
    await assertFails(setDoc(productRef(OWNER), productDoc({ unit: '' })));
    await assertFails(setDoc(productRef(OWNER), productDoc({ isDeleted: 'yes' })));
  });

  it('the product id cannot change', async () => {
    await assertFails(setDoc(productRef(OWNER), productDoc({ id: 'SOMETHING_ELSE' })));
  });

  it('owner and staff can delete products', async () => {
    await assertSucceeds(deleteDoc(productRef(STAFF)));
  });
});
