# posix-shell-java

[![Java](https://img.shields.io/badge/Java-17%2B-orange)]()
[![Build](https://img.shields.io/badge/build-Maven-blue)]()
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

A POSIX-like Unix shell built from scratch in Java — no shell-emulation libraries, no wrapping of `bash`/`sh` under the hood. Just a hand-written tokenizer, real process management via `ProcessBuilder`, and manual inter-process piping.

Originally built while working through [CodeCrafters'](https://codecrafters.io) "Build Your Own Shell" challenge, then extended beyond the core curriculum with tab completion, background jobs, and persistent history.

<!-- Suggested: a terminal recording (asciinema/terminalizer) or GIF here showing
     pipelines, tab completion, and history recall in action -->
![demo](docs/demo.gif)

## What it does

- **Command execution** — resolves executables via `PATH`, spawns and waits on child processes
- **Builtins** — `cd`, `pwd`, `echo`, `type`, `exit`, `jobs`, `declare`, `history`, `complete`
- **I/O redirection** — `>`, `>>`, `2>`, `2>>`, both truncating and appending
- **Multi-stage pipelines** — `cmd1 | cmd2 | cmd3 | ...`, mixing builtins and external processes freely
- **Background jobs** — `cmd &`, tracked and listed via `jobs`, reaped automatically
- **Interactive line editing** — powered by JLine, with a custom tab-completion widget (longest-common-prefix insertion, candidate listing on repeated tab, audible bell on no match)
- **Command history**
  - In-memory history with numbered `history` output
  - `history -r/-w/-a <file>` for reading, overwriting, and incrementally appending
  - Automatic load-on-startup / save-on-exit via `HISTFILE`
- **Shell variables** — `declare NAME=value` with POSIX-identifier validation (`` declare: `67=x': not a valid identifier ``)
- **Parameter expansion** — `$VAR` and `${VAR}`, correct inside double quotes, suppressed inside single quotes, unset/empty variables contribute nothing (not an empty-string argument)
- **Quoting & escaping** — single quotes, double quotes, backslash escapes, all handled in a single hand-rolled tokenizer with explicit state tracking

## Architecture

### Tokenizer
`tokenize()` is a single-pass, character-by-character state machine tracking single-quote / double-quote / escape state. Redirection operators (`>`, `>>`, `2>`, `2>>`), variable expansion (`$VAR`, `${VAR}`), and quote removal all happen inline during this one pass — rather than as separate post-processing steps — because *what counts as a token boundary* depends on quoting context, and that context only exists while scanning.

### Pipeline execution
Given `n` pipeline stages, the shell allocates `n-1` `PipedOutputStream`/`PipedInputStream` pairs to connect them. Each stage runs independently:

- **External stages** spawn a real OS process via `ProcessBuilder`. A stage's stdin/stdout are set to `PIPE` when connected to a neighboring stage, or `INHERIT` at the pipeline's boundaries (first stage's stdin, last stage's stdout).
- **Builtin stages** run on a dedicated `Thread`, with `System.out` temporarily redirected to the stage's output stream for the duration of the call — letting builtins participate in a pipeline (e.g. `echo foo | grep f`) without needing a separate process.
- **Feeder/drainer threads** bridge each external process's real stdin/stdout to the shared piped streams, since a process's I/O and a `PipedInputStream`/`PipedOutputStream` pair aren't the same object and need an explicit thread relaying bytes between them.

This means an `n`-stage pipeline involves up to `2n` threads running concurrently (one feeder + one drainer per external stage, plus the process itself), all synchronized only through the pipe boundaries — no shared mutable state, no explicit locks.

## Bugs I hit and fixed along the way

**1. `tail -f file | head -n 5` silently produced no output.**
`Process.getOutputStream()` returns a *buffered* stream. Writing into a downstream process's stdin via `InputStream.transferTo()` doesn't flush — the JDK only flushes on `close()`. A pipeline like `cat | wc` "accidentally" worked because `cat` hits EOF quickly, closing (and thus flushing) the stream. `tail -f` never exits, so the buffered bytes never made it to the pipe at all. Fixed by manually flushing after every chunk instead of relying on stream closure.

**2. `history -a` duplicated every previously-loaded line on first append.**
Loading history from `HISTFILE` at startup populated the in-memory list, but didn't update the "how much has already been written" offset. The next `history -a` call re-wrote everything from index 0 — including lines that came *from* that same file — producing duplicates. Fixed by syncing the offset to the loaded list's size immediately after a successful read.

**3. Unset variable expansion produced empty-string arguments instead of no argument at all.**
`${missing_var}` with nothing else in the token should cause that argument to be dropped entirely (`cmd ${missing}` → `cmd` with one fewer arg), not passed as `""`. The bug was marking a token as "started" unconditionally whenever expansion logic ran, even when the expanded value was empty. Fixed by only marking a token started when something non-empty was actually appended.

**4. `HOME` and `HISTFILE` read via `System.getProperty()` instead of `System.getenv()`.**
JVM system properties and OS environment variables are different tables. `HISTFILE=/path ./your_program.sh` sets an *environment* variable — reading it back requires `getenv()`, not `getProperty()`, which silently returns `null` and made `~` expansion and `HISTFILE` loading no-ops without any visible error.

## Scope & limitations

This implements a meaningful subset of interactive POSIX shell behavior, not a full POSIX-compliant shell. Notably absent: subshells `(...)`, command substitution `$(...)`/backticks, globbing/wildcard expansion, `&&`/`||`/`;` command chaining, signal-based job control (`fg`/`bg`/`Ctrl+Z`), and here-docs. These were deliberately out of scope for this project's goals.

## Building & running

Requires Java 17+ and Maven.

```bash
mvn compile
./your_program.sh
```

`your_program.sh` compiles and launches the shell into an interactive REPL — arrow-key history recall, tab completion, and all builtins work from there.

## Project structure
src/main/java/
├── Main.java # REPL loop, tokenizer, dispatch, pipeline & redirection logic
├── BuiltinCompleter.java # tab-completion candidate generation
├── Job.java # background job bookkeeping (PID, status, command string)
└── RedirectInfo.java # parsed args + redirect targets for a single command

## License

MIT — see [LICENSE](LICENSE).