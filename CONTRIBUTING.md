# Contributing

Read the [code of conduct](CODE_OF_CONDUCT.md) and [security policy](SECURITY.md). For ordinary bugs, include version, architecture, environment and a minimal request without credentials.

Branch from main. Keep cache behavior in [VelnaCache](https://github.com/arthurdanielp/velnacache). Update the OpenAPI document, both READMEs and tests with any contract change. Run the build and container checks in the README. Submit focused Conventional Commits and describe validation in the pull request. Contributions use the MIT license.

## Engine updates

Verify the new commit against the upstream repository. Update both bootstrap scripts and both READMEs, then align the Maven dependency and the engine version in Config. Once the exact dependency is on Maven Central, remove the bootstrap in Docker and CI, keep the Maven dependency and verify a build with an empty local repository.

## Releases

Align the POM, OCI labels, public info, OpenAPI, changelog and docs. Set the Actions secrets DOCKERHUB_USERNAME and DOCKERHUB_TOKEN using a Docker Hub token with only the permissions needed to publish. Protect release tags and restrict who can create them. The workflow accepts a vMAJOR.MINOR.PATCH tag matching the POM on main history. Only tag an approved new version. It updates latest. Pull requests and branch pushes only validate.

CI blocks publication on fixable HIGH or CRITICAL Trivy findings. Review the full scan separately, including unfixed findings. Verify both published manifests, run smoke tests after a fresh pull and check the public Docker Hub description.
