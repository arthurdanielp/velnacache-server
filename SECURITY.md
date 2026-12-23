# Security policy

Report vulnerabilities through [GitHub private reporting](https://github.com/arthurdanielp/velnacache-server/security/advisories/new). Include the version, platform, impact and minimal reproduction using synthetic data. Remove API keys, private values and identifying logs. The latest 0.x version is the maintenance target.

Use this service for development on trusted networks. With no API key, anyone who can reach it can read, overwrite and erase all entries. Even with a key, health, settings and documentation are public. Keep secrets outside images, shell history, issue reports and source control. Anyone with access to the Docker daemon may inspect container environment variables.

Bind published ports to loopback. For remote access isolate the service, terminate TLS at a reverse proxy and enforce access, rate, timeout and body limits there. Disable request header and body logging. Use a random API key and restart with a new key to rotate it. There is no per-client authorization or built-in TLS.

Capacity is an entry count. JSON trees and simultaneous requests can exhaust the heap. Set resource limits, choose conservative request sizes and monitor memory. Do not use the cache for durable data or as a secret store. Image scans do not establish production readiness.
