import { initializeTestEnvironment, assertFails, assertSucceeds } from "@firebase/rules-unit-testing"
import { doc, getDoc, getDocs, collection, setDoc, serverTimestamp, updateDoc } from "firebase/firestore"
import { readFileSync } from "node:fs"

const env = await initializeTestEnvironment({
  projectId: "demo-sleepover",
  firestore: { rules: readFileSync("firestore.rules", "utf8") }
})
function account(uid, email) {
  return env.authenticatedContext(uid, {
    email, email_verified: true, firebase: { sign_in_provider: "google.com" }
  }).firestore()
}

const owner = account("owner", "member-a@example.invalid")
const secondMember = account("secondMember", "member-b@example.invalid")
const other = account("other", "third@example.org")
const shared = "juntas/cobi__movie_1"
const personal = "privado/owner/entradas/movie_1"
const secondMemberPersonal = "privado/secondMember/entradas/movie_1"
const profile = { name: "Cobi", photo: "" }
const base = {
  work: "movie_1", persona: "cobi", seen: {}, summary: "{}", revision: 0, caught: "", updated: serverTimestamp()
}
function mark(db, path, seen, revision, last = "film") {
  return updateDoc(doc(db, path), { last, revision, updated: serverTimestamp(), seen })
}

try {
  await assertSucceeds(setDoc(doc(owner, "personas/cobi"), profile))
  await assertSucceeds(setDoc(doc(owner, "duplas/cobi"), profile))
  await assertSucceeds(setDoc(doc(owner, shared), base))
  await assertSucceeds(setDoc(doc(owner, personal), { ...base, persona: "" }))
  await assertSucceeds(mark(owner, personal, { film: true }, 1))
  await assertSucceeds(setDoc(doc(secondMember, secondMemberPersonal), { ...base, persona: "" }))
  await assertSucceeds(getDocs(collection(secondMember, "privado/secondMember/entradas")))
  await assertSucceeds(mark(secondMember, secondMemberPersonal, { film: true }, 1))
  await assertFails(getDoc(doc(owner, secondMemberPersonal)))
  await assertFails(mark(owner, secondMemberPersonal, {}, 2))
  await assertFails(setDoc(doc(secondMember, "privado/owner/entradas/movie_2"), { ...base, persona: "", work: "movie_2" }))
  const added = "juntas/cobi__movie_2"
  await assertSucceeds(setDoc(doc(secondMember, added), { ...base, work: "movie_2" }))
  await assertSucceeds(getDoc(doc(owner, added)))
  await assertFails(setDoc(doc(secondMember, "juntas/unknown__movie_1"), { ...base, persona: "unknown" }))
  await assertFails(setDoc(doc(other, "privado/other/entradas/movie_1"), { ...base, persona: "" }))
  await assertFails(setDoc(doc(other, "juntas/cobi__movie_3"), { ...base, work: "movie_3" }))
  await assertSucceeds(getDoc(doc(secondMember, shared)))
  await assertFails(mark(secondMember, personal, {}, 2))
  await assertFails(mark(secondMember, shared, { film: true, ep_1: true }, 1))
  await assertFails(mark(secondMember, shared, { film: "invalid" }, 1))
  await assertSucceeds(mark(secondMember, shared, { film: true }, 1))
  await assertFails(mark(secondMember, shared, {}, 1))
  await assertSucceeds(mark(owner, shared, {}, 2))
  await assertFails(setDoc(doc(owner, shared + "/historico/new"), { watched: true }))
  await assertFails(getDocs(collection(owner, shared + "/historico")))
  const series = "juntas/cobi__tv_1"
  await env.withSecurityRulesDisabled(async context => {
    const { revision, ...legacy } = base
    await setDoc(doc(context.firestore(), series), {
      ...legacy, work: "tv_1", seen: { ep_1: "legacy" }, last: "legacy"
    })
  })
  await assertSucceeds(mark(secondMember, series, { ep_1: "legacy", ep_2: true }, 1, "ep_2"))
  await assertSucceeds(mark(owner, series, { ep_2: true }, 2, "ep_1"))
  for (const db of [other, env.unauthenticatedContext().firestore()]) {
    await assertFails(getDocs(collection(db, "juntas")))
    await assertFails(getDoc(doc(db, shared)))
    await assertFails(setDoc(doc(db, "personas/test"), profile))
  }
  await assertFails(getDoc(doc(secondMember, personal)))
  await assertFails(getDocs(collection(secondMember, personal + "/historico")))
  await assertFails(getDocs(collection(secondMember, "privado/owner/entradas")))
  await assertFails(setDoc(doc(secondMember, "personas/new"), profile))
  await assertFails(setDoc(doc(secondMember, "personas/cobi"), { ...profile, name: "Another" }))
  await assertFails(setDoc(doc(secondMember, "duplas/cobi"), profile))
  console.log("Permissions OK")
} finally {
  await env.cleanup()
}
