import json
import os
from urllib.request import Request, urlopen

url = "http://127.0.0.1:8080/cache/python"
headers = {"Content-Type": "application/json"}
if os.getenv("API_KEY"):
    headers["X-API-Key"] = os.environ["API_KEY"]

body = json.dumps({"value": [1, 2, 3], "ttlSeconds": 300}).encode()
with urlopen(Request(url, body, headers, method="PUT"), timeout=5) as response:
    assert response.status == 204
with urlopen(Request(url, headers=headers), timeout=5) as response:
    print(json.load(response)["value"])
