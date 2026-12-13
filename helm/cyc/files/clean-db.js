// Deletes all but the newest KEEP game runs and winner lists from CouchDB.
// Reads couchdb.host/port/user/password from the cyc.properties file. No npm packages.
const fs = require('fs');

const props = Object.fromEntries(
  fs.readFileSync(process.env.CYC_PROPERTIES || '/etc/cyc/cyc.properties', 'utf8')
    .split('\n')
    .map((line) => line.trim())
    .filter((line) => line && !line.startsWith('#') && line.includes('='))
    .map((line) => [line.slice(0, line.indexOf('=')).trim(), line.slice(line.indexOf('=') + 1).trim()]),
);
const db = `http://${props['couchdb.host'] || 'localhost'}:${props['couchdb.port'] || 5984}/cyc`;
const auth = 'Basic ' + Buffer.from(`${props['couchdb.user'] || ''}:${props['couchdb.password'] || ''}`).toString('base64');
const KEEP = Number(process.env.KEEP || 300);

async function couch(path, body) {
  const res = await fetch(db + path, {
    method: body ? 'POST' : 'GET',
    headers: { authorization: auth, 'content-type': 'application/json' },
    body: body && JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`${res.status} ${path}: ${await res.text()}`);
  return res.json();
}

async function deleteAll(name, docs) {
  for (let i = 0; i < docs.length; i += 500) {
    const chunk = docs.slice(i, i + 500).map((d) => ({ _id: d._id, _rev: d._rev, _deleted: true }));
    const result = await couch('/_bulk_docs', { docs: chunk });
    const failed = result.filter((r) => r.error);
    console.log(`${name}: deleted ${chunk.length - failed.length}, failed ${failed.length}`);
  }
}

(async () => {
  const runs = await couch(`/_design/GameRun/_view/by_result?descending=true&skip=${KEEP}`);
  const ids = runs.rows.map((r) => r.value);
  const revs = ids.length ? (await couch('/_all_docs', { keys: ids })).rows.filter((r) => r.value) : [];
  await deleteAll('GameRun', revs.map((r) => ({ _id: r.id, _rev: r.value.rev })));

  const winners = await couch(`/_design/GameWinners/_view/all?descending=true&skip=${KEEP}`);
  await deleteAll('GameWinners', winners.rows.map((r) => r.value));
  console.log('Cleaner finished.');
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
