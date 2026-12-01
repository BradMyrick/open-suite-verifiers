# Trying the extension support by hand

A short tour of what the change built, in the running application, with a
demo extension whose buttons let you provoke each path. About fifteen
minutes. For every step there is what you should see, and the last section
says what would count as a bug.

Files beside this checklist:

| File | What |
|---|---|
| `demo-extension.jar` | the extension. Built from this source against the suite as compiled by `./build.sh`. |
| `src/DemoExtension.java` | its source, commented. A reasonable starting point for an extension of your own. |
| `build.sh` | rebuilds the jar after the suite changes: `./build.sh /path/to/open-suite`. |
| `versions.sh` | prints what a result is read against, for a report: `./versions.sh /path/to/open-suite`. |

The demo's tab is laid out like the suite's own histories. A bar of actions
along the top. Under it the view filter and a search. Then the events table,
newest at the top: one row for everything the suite did for the extension,
with the thread it ran on. Under that, the details of the row chosen. And a
status bar along the bottom with the counts, and what the extension's thread
is doing.

## Set up

In the suite's tree (the [README](README.md) says which):

```bash
./build.sh && ./run.sh
```

The application needs a display on the machine you run it on.

Expect on the console, as you go: a few lines beginning with `ERROR`, with a
stack trace, for the steps where you make the demo throw or hang. They are the
suite reporting what the demo did, on purpose. They are not failures.

## A. First load

1. Extensions > Installed > Add. Type Java. File: `demo-extension.jar`, in
   this folder. Next.

You should see:

- a `demo` row, Loaded ticked, Auto-reload ticked. Details: Status `Loaded`.
  Output: `Loaded demo.DemoExtension as demo (opensuite-ext-demo).` Errors: empty.
- a `demo` tab at the far right of the tab strip, with Events and About tabs
  of its own.
- `Demo` in the menu bar, between Repeater and View, and `Demo` under View.
- on the Events tab, one row: Source `Suite`, Event `init`, Thread
  `opensuite-ext-demo`, chosen, so its details show beneath.
- the status bar: `Events: 1`, and at the right `Running on
  opensuite-ext-demo`.
- the window never freezes at any point in this tour.

## B. Send to, from another tool

2. Make the proxy history have a row (browse somewhere through the proxy, or
   use any existing history). Right-click a row. `Send to demo` is in the menu.

3. Choose it. Do it again from a request editor (Repeater, or Intercept), and
   from a node of the site map.

You should see, each time: a new `Send to` row at the top of the table with
`GET /...` (or the request's own line) in Event and `opensuite-ext-demo` in
Thread, chosen so its details show. The status bar's `Sent from other tools`
count goes up by one. If you were on another tab, the `demo` tab gets an
unread dot until you open it. The menu closes at once.

## C. Listeners and the menu

4. Demo > Note the time. A `Menu` row appears, and its Thread column reads
   `AWT-EventQueue-0`. Its details say so: that row came from the extension's
   own Swing code, which runs on the event thread. It is the one exception, and
   the details of every other row say "the extension's own thread".

5. Click **Add an issue**. An `Issue` row: `From the demo extension`, on
   `opensuite-ext-demo`. The dashboard and All issues list it (Low,
   Tentative). The status bar's `Issues raised` goes up.

6. Click **Record a request**. A `Site map` row:
   `http://example.com/from/the/demo/extension`. The logger and history have a
   `demo` entry; the site map lists example.com.

7. Click **Change a setting**. A `Setting` row: `demo.pokes`, and its details
   show what it is now. The status bar's `Settings set` goes up by one.

8. Change anything else in Settings (a hotkey, the theme, anything), then
   look back. No new row: the suite just changed a dozen settings, and the
   demo is told of all of them, but it listens for its own only. `Settings
   set` has not moved.

9. Type `Send` in the search box. The table keeps only the `Send to` rows,
   and the filter reads `View filter: Showing 3 of 8 events for "Send"`
   (with your own numbers). Open the filter button (the funnel) and choose
   *Show all events*.

## D. Errors and hangs

10. Click **Throw in a listener**. The Errors tab under Installed says `its
    ScopeListener callback threw: java.lang.IllegalStateException: thrown on
    purpose by the demo extension`. Status is still `Loaded`. Send it another
    message: it still arrives.

11. Click **Hang for 20 seconds**. A `Thread` row: `hanging for 20 seconds`.
    The status bar at the right reads `Hanging for 20 seconds`. The window
    stays usable. Five seconds later:

    - under Installed, the name turns red: `demo (unresponsive)`;
    - Details: Status `Unresponsive`, a Why line, and **Resume** enabled;
    - the event log (Event log, bottom left) has `Extension demo is
      unresponsive: a call has been running for 5 seconds...`;
    - Errors has a line saying so.

    Try `Send to demo` now. It returns at once and no row is added: the event
    log and Errors say `1 events have been dropped while it is paused`.

12. Click **Resume** under Installed. Status `Loaded`, the name is back to
    normal. Around the twenty-second mark a `Thread` row says `woke up`, and
    the demo's status bar reads `Responsive`. A Send to arrives again.

13. Click **Hang for good**. A `Thread` row: `hanging until the suite
    restarts`. The status bar reads `Hanging until the suite restarts`. Five
    seconds later it is `Unresponsive` again. Now click **Remove**.

    - The row stays. It does not vanish. Status: `Won't unload until restart`,
      Why: `Its thread is still running, so its classes stay loaded until
      Open Suite is restarted.`
    - The `demo` tab and the `Demo` menu are gone, `Send to demo` is gone from
      every menu, `Demo` is gone from View.
    - The event log has exactly one unresponsive event for this, not a second
      one from the removal.
    - Remove again: nothing changes. Tick Loaded: a note says its earlier copy
      is still running.

14. Quit and start again (`./run.sh`). The demo loads again by itself (its
    Auto-reload box and Settings > Extensions > Automatically reload
    extensions on startup are both ticked) and it is responsive.

## E. The Loaded box, and a plain Remove

15. Untick Loaded on the row. The tab and the menu go at once, Status `Not
    loaded`. Tick it: they come back, and the Events table starts afresh with
    a new `init` row (a new copy, on a new thread).

16. Remove while it is responsive. The row goes. No errors.

## F. Saved state

17. Step 16 removed the demo, so Add the jar again. Send it two messages and
    add an issue. Open Suite > Save state, and save to a file. Remove the
    row. Open Suite > Restore state from that file, then Add the jar again.

    The status bar reads `Sent from other tools: 2` and `Issues raised: 1`,
    and there is a `Suite` row: `state restored: sent=2;issues=1;...`. The
    state waited for the extension.

## G. The library folder

18. Settings > Extensions > Java environment: set the folder to a path that
    does not exist. Remove the demo and Add the jar again. Details: Status
    `Loaded`, Errors says the folder is not a folder and no library jars were
    added. Clear the setting.

## What would count as a bug

- The window freezing, for any step, even while the demo is hung.
- A row raised by the suite (a send, an issue, a site map change, a setting)
  whose Thread column is anything other than `opensuite-ext-demo`.
- A `Send to` menu that waits before closing.
- A second unresponsive event when you Remove a hung extension.
- A hung extension's row disappearing on Remove instead of saying it will not
  unload until restart.
- Anything of a removed extension left behind: a tab, a menu, a View entry, a
  Send to entry.
- The suite failing to start with an extension listed, or a project failing to
  open after an extension was loaded.
- An extension marked unresponsive without the event log saying so.
