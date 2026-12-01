package demo;

import opensuite.core.HttpMessage;
import opensuite.core.HttpService;
import opensuite.core.Issue;
import opensuite.core.LogEntry;
import opensuite.core.SuiteContext;
import opensuite.core.ToolModule;
import opensuite.ui.RowSelection;
import opensuite.ui.Theme;
import opensuite.ui.Ui;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * An extension for trying Open Suite's extension support by hand.
 *
 * Load demo-extension.jar under Extensions > Installed. Its "demo" tab is
 * laid out like the suite's own histories: a bar of actions, a view filter,
 * the events the suite raised for this extension over the details of the one
 * chosen, and a status bar. The buttons let you provoke each path: a message
 * sent from another tool, an issue, a change of setting, a listener that
 * throws, one that hangs, and one that hangs for good. Every event names the
 * thread it ran on, which is never the event thread. The counters survive a
 * saved project through saveState.
 *
 * Three things every extension has to keep to, visible here:
 * nothing touches Swing except on the event thread, so the tab is built
 * there with invokeAndWait from tabs(), and every later change is posted;
 * a listener must return promptly, so it leaves a request and raises an
 * event rather than blocking; and a listener on settings sees every setting
 * in the suite, so this one looks only at its own.
 */
public class DemoExtension implements ToolModule {
    private static final HttpService EXAMPLE = new HttpService("example.com", 80, false);
    private static final String SETTING = "demo.pokes";
    private static final String[] COLUMNS = {"#", "Time", "Source", "Thread", "Event"};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private SuiteContext ctx;
    private String threadName = "";
    /** What the next event raised for this extension should do. Set on the event thread by a button, taken on the extension's thread. */
    private volatile String pending = "";
    private final AtomicInteger sent = new AtomicInteger(), issues = new AtomicInteger(), settings = new AtomicInteger();
    private int pokes;

    // The table of events exists from the start, because init() logs before there is anything on screen.
    private final Events events = new Events();
    private final AtomicInteger numbers = new AtomicInteger();
    private JButton viewFilter;
    private JTextField search;
    private DefaultTableModel details;
    private JTable detailTable;
    private JPanel detailPane;
    private JLabel sentLabel, issuesLabel, settingsLabel, eventsLabel, stateLabel;

    @Override public String name() { return "demo"; }

    @Override public boolean alwaysTabbed() { return true; }

    @Override public void init(SuiteContext ctx) {
        this.ctx = ctx;
        threadName = Thread.currentThread().getName();
        ctx.addIssueListener(i -> {
            issues.incrementAndGet();
            event("Issue", i.title(), "severity " + i.severity().toString().toLowerCase(java.util.Locale.ROOT));
            showCounts();
        });
        ctx.addSiteMapListener(e -> {
            event("Site map", e.url(), "recorded by " + e.tool());
            act();
        });
        ctx.addScopeListener(this::act);
        ctx.settings().addListener(key -> {
            // Every setting in the suite passes through here. Only this extension's own are worth a row.
            if (!key.startsWith("demo.")) return;
            settings.incrementAndGet();
            event("Setting", key, "is now " + ctx.settings().get(key, ""));
            showCounts();
        });
        event("Suite", "init", "the extension was loaded, and its init was called");
    }

    /** What a button asked for, done here on the extension's thread. */
    private void act() {
        String action = pending;
        pending = "";
        switch (action) {
            case "hang" -> {
                event("Thread", "hanging for 20 seconds", "it can be interrupted");
                state("Hanging for 20 seconds");
                sleep(20_000);
                event("Thread", "woke up", "the 20 seconds are over");
                state("Responsive");
            }
            case "stick" -> {
                event("Thread", "hanging until the suite restarts", "it ignores interrupts");
                state("Hanging until the suite restarts");
                stick();
            }
            case "throw" -> throw new IllegalStateException("thrown on purpose by the demo extension");
            default -> { }
        }
    }

    @Override public SuiteContext.MessageSink sink() {
        return (svc, req, resp, caption) -> {
            sent.incrementAndGet();
            event("Send to", req == null ? "(no request)" : req.method() + " " + req.requestTarget(),
                    req == null ? "nothing was sent" : "to " + svc.url());
            showCounts();
        };
    }

    @Override public JMenu[] menus() {
        JMenu menu = new JMenu("Demo");
        menu.setFont(Ui.PLAIN);
        JMenuItem item = new JMenuItem("Note the time");
        item.setFont(Ui.PLAIN);
        item.addActionListener(e -> event("Menu", "noted from the menu", "the menu is the extension's own Swing code, so this ran on the event thread"));
        menu.add(item);
        return new JMenu[]{ menu };
    }

    /** The tab is built on the event thread, and handed back from here. Nothing of it is touched from the extension's thread. */
    @Override public Tab[] tabs() {
        Tab[][] out = new Tab[1][];
        try {
            SwingUtilities.invokeAndWait(() -> out[0] = build());
        } catch (Exception e) {
            throw new IllegalStateException("the demo extension could not build its tab", e);
        }
        return out[0];
    }

    private Tab[] build() {
        JTable table = events.table;
        Ui.styleTable(table);
        Ui.distributeWidths(table, 44, 84, 92, 176, 720);
        Ui.newestFirst(table, 0);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // The bar of actions: at the left what the suite does for this extension, at the right what makes it go wrong.
        JPanel actions = new JPanel(new BorderLayout());
        actions.setOpaque(false);
        actions.setBorder(Ui.pad(10, 10, 9, 3));
        actions.add(Ui.row(
                button("Add an issue", "Raise an issue through the context: the dashboard lists it, and this extension is told", () -> {
                    ctx.addIssue(new Issue("From the demo extension", Issue.Severity.LOW, Issue.Confidence.TENTATIVE,
                            EXAMPLE, "/", "", "Raised by a button of the demo extension.", "", "", null, null));
                }),
                button("Record a request", "Put a request in the history and the site map through the context", () -> {
                    LogEntry e = ctx.record("demo", EXAMPLE, new HttpMessage(
                            "GET /from/the/demo/extension HTTP/1.1\r\nHost: example.com\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1)));
                    ctx.siteMapChanged(e);
                }),
                button("Change a setting", "Set this extension's own setting through the context; this extension is told of the change",
                        () -> ctx.settings().set(SETTING, String.valueOf(++pokes)))), BorderLayout.WEST);
        actions.add(Ui.row(
                button("Throw in a listener", "Have a listener throw on the extension's thread. The suite carries on, and the Errors tab says so",
                        () -> ask("throw")),
                button("Hang for 20 seconds", "Have a listener block the extension's thread for 20 seconds. After 5 it is marked unresponsive",
                        () -> ask("hang")),
                button("Hang for good", "Have a listener block the extension's thread for good, ignoring interrupts. Remove then says it will not unload until a restart",
                        () -> ask("stick"))), BorderLayout.EAST);

        // The view filter and the search, as the suite's histories have them.
        viewFilter = Ui.filterButton();
        viewFilter.addActionListener(e -> {
            JPopupMenu m = new JPopupMenu();
            m.add(item("Show all events", () -> search.setText("")));
            m.add(item("Clear events", events::clear));
            m.show(viewFilter, 0, viewFilter.getHeight());
        });
        search = Ui.searchField(22);
        search.setToolTipText("Show only events containing this text");
        search.getDocument().addDocumentListener(new DocumentListener() {
            void gone() { filter(); }
            public void insertUpdate(DocumentEvent e) { gone(); }
            public void removeUpdate(DocumentEvent e) { gone(); }
            public void changedUpdate(DocumentEvent e) { gone(); }
        });
        JPanel viewBar = Ui.filterBar(viewFilter, search);
        viewBar.setBorder(Ui.pad(5, 10, 20, 3));   // the table starts 20px under the view filter
        JPanel bars = Ui.vbox(actions, viewBar);

        // The events over the details of the one chosen, as the Logger lays out its history and its viewer.
        details = new DefaultTableModel(new Object[]{"Item", "Detail"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable detailTable = new JTable(details);
        Ui.styleTable(detailTable);
        Ui.exactWidths(detailTable, 210, 760);
        this.detailTable = detailTable;
        JScrollPane tableScroll = Ui.scrollPlain(table);
        tableScroll.setBorder(BorderFactory.createMatteBorder(1, 1, 1, 0, Theme.BORDER));
        JPanel tableWrap = new JPanel(new BorderLayout());
        tableWrap.setBackground(Theme.BG);
        tableWrap.setBorder(Ui.pad(0, 0, 2, 0));
        tableWrap.add(tableScroll, BorderLayout.CENTER);
        detailPane = new JPanel(new BorderLayout());
        detailPane.setBackground(Theme.BG);
        detailPane.setBorder(BorderFactory.createMatteBorder(2, 0, 0, 0, Theme.BG));
        showNothing();
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableWrap, detailPane);
        split.setDividerSize(1);
        // The events have rather less than half the height, and the details the rest.
        Ui.balance(split, 0.42);
        RowSelection.watch(table, row -> events.at(row), () -> {
            int r = table.getSelectedRow();
            if (r < 0) showNothing();
            else showDetail(events.at(table.convertRowIndexToModel(r)));
        });

        JPanel root = new JPanel(new BorderLayout());
        root.add(bars, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        root.add(statusBar(), BorderLayout.SOUTH);
        stateLabel.setText("Running on " + threadName);
        viewFilterText();
        showCounts();
        return new Tab[]{ new Tab("Events", root), new Tab("About", about()) };
    }

    private JPanel about() {
        JTextArea note = Ui.note("""
                This is an extension loaded at run time. Its tab, its menu (Demo, in the menu bar) and its \
                "Send to demo" entry (on the right-click menu of any request) were all added after the window was built.

                Every row of the Events table is something the suite did for this extension, and the Thread column \
                names the thread it ran on. It is opensuite-ext-demo for everything the suite raises, and never the \
                event thread. The one exception is a row that comes from this extension's own menu, which is its \
                own Swing code and runs on the event thread, like any menu.

                Right-click a request in the proxy history and choose Send to demo, then watch the table here. \
                The buttons at the top right make this extension misbehave on purpose: throw, hang, or hang for \
                good. What the suite does about each is described in the checklist that came with this extension.""");
        JPanel pane = new JPanel(new BorderLayout());
        pane.setBackground(Theme.BG);
        pane.setBorder(Ui.pad(14, 16, 14, 16));
        pane.add(note, BorderLayout.NORTH);
        return pane;
    }

    /** The strip along the bottom: what has happened so far, and what the extension's thread is doing. */
    private JComponent statusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.CHROME);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER), Ui.pad(0, 13, 0, 14)));
        bar.setPreferredSize(new Dimension(10, Ui.tall(40)));
        sentLabel = statusLabel();
        issuesLabel = statusLabel();
        settingsLabel = statusLabel();
        eventsLabel = statusLabel();
        stateLabel = statusLabel();
        JPanel west = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        west.setOpaque(false);
        west.add(sentLabel);
        west.add(Box.createHorizontalStrut(26));
        west.add(issuesLabel);
        west.add(Box.createHorizontalStrut(26));
        west.add(settingsLabel);
        west.add(Box.createHorizontalStrut(26));
        west.add(eventsLabel);
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        east.setOpaque(false);
        east.add(stateLabel);
        bar.add(centred(west), BorderLayout.WEST);
        bar.add(centred(east), BorderLayout.EAST);
        return bar;
    }

    private static JLabel statusLabel() {
        JLabel l = new JLabel(" ");
        l.setFont(Ui.PLAIN);
        return l;
    }

    /** A row held at its own height, centred in the bar. */
    private static JComponent centred(JComponent row) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.add(row);
        return p;
    }

    private static JButton button(String text, String tip, Runnable action) {
        JButton b = Ui.button(text, tip);
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, Ui.tall(22)));
        b.addActionListener(e -> action.run());
        return b;
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem mi = new JMenuItem(text);
        mi.setFont(Ui.PLAIN);
        mi.addActionListener(e -> action.run());
        return mi;
    }

    // ---- events ----

    /** One thing the suite did for this extension. */
    record Event(int number, String time, String source, String thread, String text, String detail) { }

    /** The events, oldest last in the model; the table shows the newest at the top. Touched on the event thread only. */
    private final class Events extends AbstractTableModel {
        private final List<Event> list = new ArrayList<>();
        private final JTable table = new JTable(this);

        @Override public int getRowCount() { return list.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int c) { return COLUMNS[c]; }
        @Override public Object getValueAt(int r, int c) {
            Event e = list.get(r);
            return switch (c) {
                case 0 -> e.number();
                case 1 -> e.time();
                case 2 -> e.source();
                case 3 -> e.thread();
                default -> e.text();
            };
        }

        Event at(int modelRow) { return list.get(modelRow); }

        void add(Event e) {
            list.add(e);
            int r = list.size() - 1;
            fireTableRowsInserted(r, r);
            // The newest is chosen, so its details show at once, as a history shows the row just clicked.
            int view = table.convertRowIndexToView(r);
            if (view >= 0) {
                table.setRowSelectionInterval(view, view);
                table.scrollRectToVisible(table.getCellRect(view, 0, true));
            }
            viewFilterText();
        }

        void clear() {
            if (list.isEmpty()) return;
            list.clear();
            fireTableDataChanged();
            viewFilterText();
        }
    }

    /** A row in the table, from whatever thread this is called on; the table itself is touched on the event thread. */
    private void event(String source, String text, String detail) {
        Event row = new Event(numbers.incrementAndGet(), LocalTime.now().format(CLOCK), source,
                Thread.currentThread().getName(), text, detail);
        SwingUtilities.invokeLater(() -> events.add(row));
    }

    private void filter() {
        String q = search.getText().strip();
        TableRowSorter<?> sorter = (TableRowSorter<?>) events.table.getRowSorter();
        sorter.setRowFilter(q.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(q), 2, 4));
        viewFilterText();
    }

    private void viewFilterText() {
        if (viewFilter == null) return;   // an event that arrived before there was anything on screen
        String q = search.getText().strip();
        int shown = events.table.getRowCount(), all = events.list.size();
        viewFilter.setText(q.isEmpty() ? "View filter: Showing all events"
                : "View filter: Showing " + shown + " of " + all + " events for \"" + q + "\"");
    }

    private void showDetail(Event e) {
        details.setRowCount(0);
        details.addRow(new Object[]{"Number", e.number()});
        details.addRow(new Object[]{"Time", e.time()});
        details.addRow(new Object[]{"Source", e.source()});
        details.addRow(new Object[]{"Event", e.text()});
        if (!e.detail().isEmpty()) details.addRow(new Object[]{"Detail", e.detail()});
        details.addRow(new Object[]{"Thread", e.thread()});
        details.addRow(new Object[]{"Where it ran", e.thread().startsWith("opensuite-ext-")
                ? "the extension's own thread, as everything the suite raises for it does"
                : "the event thread: this came from the extension's own Swing code"});
        detailPane.removeAll();
        detailPane.add(Ui.scroll(detailTable), BorderLayout.CENTER);
        detailPane.revalidate();
        detailPane.repaint();
    }

    private void showNothing() {
        detailPane.removeAll();
        JLabel hint = Ui.label("Choose an event to see its details.");
        hint.setForeground(Theme.MUTED);
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(Theme.BG);
        p.add(hint);
        detailPane.add(p, BorderLayout.CENTER);
        detailPane.revalidate();
        detailPane.repaint();
    }

    private void showCounts() {
        SwingUtilities.invokeLater(() -> {
            if (sentLabel == null) return;
            sentLabel.setText("Sent from other tools: " + sent.get());
            issuesLabel.setText("Issues raised: " + issues.get());
            settingsLabel.setText("Settings set: " + settings.get());
            eventsLabel.setText("Events: " + events.list.size());
        });
    }

    /** What the extension's thread is doing, for the status bar. */
    private void state(String text) {
        SwingUtilities.invokeLater(() -> { if (stateLabel != null) stateLabel.setText(text); });
    }

    // ---- helpers ----

    /** Leave {@code action} for the extension's thread and raise an event it listens for. */
    private void ask(String action) {
        pending = action;
        ctx.scopeChanged();
    }

    private static void sleep(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException woken) { Thread.currentThread().interrupt(); }
    }

    private static void stick() {
        while (true) {
            try { Thread.sleep(60_000); }
            catch (InterruptedException ignored) { }
        }
    }

    @Override public java.io.Serializable saveState() { return "sent=" + sent.get() + ";issues=" + issues.get() + ";settings=" + settings.get(); }

    @Override public void restoreState(Serializable state) {
        for (String part : String.valueOf(state).split(";")) {
            String[] pair = part.split("=", 2);
            if (pair.length != 2) continue;
            try {
                int n = Integer.parseInt(pair[1].trim());
                if (pair[0].equals("sent")) sent.set(n);
                if (pair[0].equals("issues")) issues.set(n);
                if (pair[0].equals("settings")) settings.set(n);
            } catch (NumberFormatException ignored) { }
        }
        event("Suite", "state restored", String.valueOf(state));
        showCounts();
    }

    @Override public void shutdown() { ctx.alert("demo", "The demo extension was shut down."); }
}
