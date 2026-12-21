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

const owner = account("owner", "kindbarros@gmail.com")
const mari = account("mari", "lyndsaym49@gmail.com")
const other = account("other", "third@example.org")
const shared = "juntas/cobi__movie_1"
const personal = "privado/owner/entradas/movie_1"
const mariPersonal = "privado/mari/entradas/movie_1"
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
  await assertSucceeds(setDoc(doc(mari, mariPersonal), { ...base, persona: "" }))
  await assertSucceeds(getDocs(collection(mari, "privado/mari/entradas")))
  await assertSucceeds(mark(mari, mariPersonal, { film: true }, 1))
  await assertFails(getDoc(doc(owner, mariPersonal)))
  await assertFails(mark(owner, mariPersonal, {}, 2))
  await assertFails(setDoc(doc(mari, "privado/owner/entradas/movie_2"), { ...base, persona: "", work: "movie_2" }))
  const added = "juntas/cobi__movie_2"
  await assertSucceeds(setDoc(doc(mari, added), { ...base, work: "movie_2" }))
  await assertSucceeds(getDoc(doc(owner, added)))
  await assertFails(setDoc(doc(mari, "juntas/unknown__movie_1"), { ...base, persona: "unknown" }))
  await assertFails(setDoc(doc(other, "privado/other/entradas/movie_1"), { ...base, persona: "" }))
  await assertFails(setDoc(doc(other, "juntas/cobi__movie_3"), { ...base, work: "movie_3" }))
  await assertSucceeds(getDoc(doc(mari, shared)))
  await assertFails(mark(mari, personal, {}, 2))
  await assertFails(mark(mari, shared, { film: true, ep_1: true }, 1))
  await assertFails(mark(mari, shared, { film: "invalid" }, 1))
  await assertSucceeds(mark(mari, shared, { film: true }, 1))
  await assertFails(mark(mari, shared, {}, 1))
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
  await assertSucceeds(mark(mari, series, { ep_1: "legacy", ep_2: true }, 1, "ep_2"))
  await assertSucceeds(mark(owner, series, { ep_2: true }, 2, "ep_1"))
  for (const db of [other, env.unauthenticatedContext().firestore()]) {
    await assertFails(getDocs(collection(db, "juntas")))
    await assertFails(getDoc(doc(db, shared)))
    await assertFails(setDoc(doc(db, "personas/test"), profile))
  }
  await assertFails(getDoc(doc(mari, personal)))
  await assertFails(getDocs(collection(mari, personal + "/historico")))
  await assertFails(getDocs(collection(mari, "privado/owner/entradas")))
  await assertFails(setDoc(doc(mari, "personas/new"), profile))
  await assertFails(setDoc(doc(mari, "personas/cobi"), { ...profile, name: "Another" }))
  await assertFails(setDoc(doc(mari, "duplas/cobi"), profile))
  console.log("Permissions OK")
} finally {
  await env.cleanup()
}
