# OT-EXT-RUN: running a loaded Java extension as a tool

A hand-verification kit for Open Suite. OT-EXT-RUN, "Extensions > Installed >
Running a loaded Java extension as a tool", is the change by which the suite
runs a Java extension from a jar loaded while it runs. The kit is a demo
extension whose buttons provoke each path, and a checklist of what to try and
what to expect. It is not part of Open Suite.

## What it exercises

- Loading a jar while the suite runs.
- Send to, from the history, an editor and the site map.
- Listeners told of issues, site map changes and setting changes.
- A listener that throws.
- A listener that hangs: marked unresponsive after five seconds, and it can be
  resumed.
- A listener that hangs for good: after it, Remove leaves the row saying it
  will not unload until restart.
- The Loaded box.
- Saved state.
- The library folder.
- Loading again on startup.

## The change, and where to report

The change is on branch `ot-ext-run` of Brad's fork of Open Suite. Its pull
request to the upstream `main` is
[scottsturrock/open-suite#41](https://github.com/scottsturrock/open-suite/pull/41).

Report a result as a comment on that pull request: what you saw for each of the
checklist's parts, anything from its "What would count as a bug" list that
happened, and the output of `versions.sh`.

## What you need

- Open Suite built from a tree that has the extension work: that branch, or
  anything that includes it. Its `./build.sh` must have been run there, so that
  `build/opensuite` exists. On the upstream `main` of 1 December 2026 a jar is
  not run at all.
- Java 25.
- A display.

## Build the jar

The committed `demo-extension.jar` is ready to load. Rebuild it only after the
suite has changed:

```bash
./build.sh /path/to/open-suite
```

or, with `OPENSUITE_HOME` set to the suite's tree, `./build.sh`. No path is
assumed. Without a path, without `javac` and `jar`, or without
`build/opensuite` in the suite, the script says what is missing and fails.

## Load it

Start the suite (`./run.sh` in its tree). Extensions > Installed > Add. Type
Java. File: `demo-extension.jar`, in this folder.

## Lines that begin with ERROR

While the checklist's deliberate failures are provoked, the suite's console
prints a few lines beginning with `ERROR`, with a stack trace. They are
expected: the suite reporting what the demo did on purpose. They are not
failures.

## What the committed jar was built against

Open Suite at commit `9d4bd0b` on branch `ot-ext-run`, with Temurin 25.0.5.1.
`versions.sh` prints the jar's SHA-256 for a report.

## The checklist

[CHECKLIST.md](CHECKLIST.md) has eighteen steps in seven parts, each with what
to expect, then a list of what would count as a bug. Take the steps in order:
later ones rely on the state the earlier ones leave.
