# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [0.1.0] - 2026-01-19

### Added

* Initial release of **async-bulkhead-spring-poc**.
* Async bulkhead proof-of-concept built on Spring Boot 4.
* Fail-fast admission (no queue) with immediate rejection on saturation.
* Clear separation between admission, downstream execution, and terminal accounting.
* Terminal outcomes tracked: `SUCCESS`, `FAILURE`, `CANCELLED`.
* Virtual Threads support enabled by default.
* Simple HTML UI dashboard to observe bulkhead state, counters, generate load, and cancel in-flight operations.
* JSON API endpoints for submitting work, testing admission, and issuing cancellations.
* Configurable bulkhead limits and downstream simulation via `application.properties`.

### Notes

* This is a **brand new project** and an **experimental proof-of-concept**.
* Not intended for production use.
* APIs and behavior may change without notice before `1.0.0`.

---

[0.1.0]: https://github.com/<your-org-or-user>/async-bulkhead-spring-poc/releases/tag/v0.1.0
