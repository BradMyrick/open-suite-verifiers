# Open Suite verifiers

Hand-verification kits for [Open Suite](https://github.com/scottsturrock/open-suite).
A kit is a small program a person loads into the running suite, and a written
checklist of what to try and what to expect. One kit to a change.

The kits are not part of Open Suite. Each lives in its own folder.

## Using a kit

1. Read the kit's README. It says what the kit exercises, what it needs, and
   how to build and load it.
2. Build the jar, if the kit's README says it needs building.
3. Load it into the running suite, as the kit's README says.
4. Follow the kit's CHECKLIST.md, step by step, and note what you see for each
   of its parts.

## Reporting a result

Comment on the change's pull request. The kit's README has the link. Give:

- what you saw for each of the checklist's parts;
- anything from the checklist's "What would count as a bug" list that happened;
- the output of the kit's `versions.sh`, which prints what the result should
  be read against: the suite's path, commit and branch, the Java version, and
  the jar's SHA-256.

## Kits

- [OT-EXT-RUN](ot-ext-run-manual/README.md): running a loaded Java extension
  as a tool. Eighteen steps in seven parts.

## Licence

The kits are released under the **GNU Affero General Public License v3.0**,
the same licence as Open Suite. The full text is in [LICENSE](LICENSE).
