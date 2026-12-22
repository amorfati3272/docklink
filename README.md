# DockLink ecosystem

This branch hosts SDKs, add-ons and shared resources for DockLink and Dock22. It starts with documentation and an empty catalog. No SDK binaries or plug-ins are published yet.

## Contributing

- Start add-on or SDK work from `ecosystem` and open your pull request against `ecosystem`.
- Use `addon/<name>` or `sdk/<name>` for those branches. Include installation steps, license, supported versions, required permissions and a test example.
- For Android app changes, start from `main` and submit a separate `feature/<name>` pull request to `main`.
- Keep this tree separate from the application. Do not merge this entire branch into `main` or `stable`. Link related pull requests for changes spanning both trees.

## Directory guide

- [SDKs](sdk/) and [protocol](protocol/) for integration developers
- [Official](addons/official/), [community](addons/community/) and [experimental](addons/experimental/) add-ons
- [Companion apps](companions/), [profiles](profiles/), [automations](automations/) and [themes](themes/)
- [Catalog](registry/index.json), [templates](templates/), [examples](examples/), [tools](tools/) and [documentation](docs/)

The catalog is metadata only. Listing an entry does not install or execute it.
