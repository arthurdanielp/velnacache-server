const url = 'http://127.0.0.1:8080/cache/javascript';
const headers = {'Content-Type': 'application/json'};
if (process.env.API_KEY) headers['X-API-Key'] = process.env.API_KEY;
const put = await fetch(url, {
  method: 'PUT', headers, body: JSON.stringify({value: true, ttlSeconds: 300})
});
if (!put.ok) throw Error('PUT ' + put.status);
const get = await fetch(url, {headers});
if (!get.ok) throw Error('GET ' + get.status);
console.log((await get.json()).value);
