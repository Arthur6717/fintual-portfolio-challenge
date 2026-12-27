#!/usr/bin/env python3
"""Extract the turns of the current Claude Code session for /save-conversation.

Usage: extract_session.py [SESSION_ID] [--log LOG_PATH] [--limit N]

Reads the session transcript (~/.claude/projects/<project>/<session>.jsonl) and
prints one JSON object with the session id and its turns. Each turn holds the
user's prompt (verbatim), the local commands run before it, the questions Claude
asked with the user's answers, Claude's final reply and the files Claude edited.
A skill invoked as a slash command (e.g. /speckit-implement) counts as a prompt:
its text is the command and its arguments only, never the skill body injected
after it. The /save-conversation run itself is left out, and so is the automatic
summary written when a session is compacted.

SESSION_ID may belong to a session started from another folder (e.g. a design
session): it is looked up in this project's transcript folder first, then in
every project folder.

--log drops the turns of this session already logged in LOG_PATH, and --limit
returns at most N of the remaining turns, so a long session can be saved in
batches. `remaining` in the output says how many turns are still left after them.
"""
import argparse
import glob
import json
import os
import re
import subprocess
import sys
from datetime import datetime

SAVE_COMMAND = "/save-conversation"
SKILL_BODY_PREFIX = "Base directory for this skill:"  # how an injected skill body starts
EDIT_TOOLS = {"Edit", "Write", "MultiEdit", "NotebookEdit"}
MAX_REPLY_LINES = 10  # longer replies are summarized in the log


def project_root():
    try:
        out = subprocess.run(["git", "rev-parse", "--show-toplevel"],
                             capture_output=True, text=True, check=True)
        return out.stdout.strip()
    except (subprocess.CalledProcessError, FileNotFoundError):
        return os.getcwd()


def transcript_dir(root):
    config = os.environ.get("CLAUDE_CONFIG_DIR", os.path.expanduser("~/.claude"))
    return os.path.join(config, "projects", re.sub(r"[^A-Za-z0-9]", "-", root))


def find_transcript(folder, session_id):
    if session_id and re.fullmatch(r"[0-9a-fA-F-]{36}", session_id):
        path = os.path.join(folder, session_id + ".jsonl")
        if os.path.isfile(path):
            return path
        # A session started from another folder lives in that folder's transcripts.
        matches = glob.glob(os.path.join(os.path.dirname(folder), "*", session_id + ".jsonl"))
        if matches:
            return matches[0]
        sys.exit("No transcript found for session %s." % session_id)
    marker = "<command-name>%s</command-name>" % SAVE_COMMAND
    for path in sorted(glob.glob(os.path.join(folder, "*.jsonl")),
                       key=os.path.getmtime, reverse=True):
        with open(path, encoding="utf-8") as f:
            if marker in f.read():
                return path
    sys.exit("No transcript in %s contains a %s run." % (folder, SAVE_COMMAND))


def fence_for(text):
    """A backtick fence longer than any backtick run in the text (at least 4)."""
    longest = max((len(m) for m in re.findall(r"`+", text)), default=0)
    return "`" * max(4, longest + 1)


def tag(text, name):
    m = re.search(r"<%s>(.*?)</%s>" % (name, name), text, re.S)
    return m.group(1).strip() if m else ""


def local_date(timestamp):
    try:
        return datetime.fromisoformat(timestamp.replace("Z", "+00:00")).astimezone().date().isoformat()
    except (AttributeError, ValueError):
        return None


def message_text(entry):
    """The text of a transcript message, whether its content is a string or a list of blocks."""
    content = entry.get("message", {}).get("content")
    if isinstance(content, list):
        return "\n".join(b.get("text", "") for b in content if b.get("type") == "text")
    return content or ""


def result_text(block):
    content = block.get("content")
    if isinstance(content, list):
        return "\n".join(b.get("text", "") for b in content if b.get("type") == "text")
    return content or ""


def active_branch(path):
    """The entries of the conversation as it stands, oldest first.

    The transcript is a tree: a rewound or edited prompt leaves its old branch in
    the file. Walking back from the last entry through parentUuid (or
    logicalParentUuid across a compaction) keeps only the branch the user sees.
    """
    entries, order = {}, []
    with open(path, encoding="utf-8") as f:
        for line in f:
            try:
                entry = json.loads(line)
            except json.JSONDecodeError:
                continue
            if entry.get("uuid") and not entry.get("isSidechain"):
                entries[entry["uuid"]] = entry
                order.append(entry["uuid"])
    def parent(entry):
        return entry.get("parentUuid") or entry.get("logicalParentUuid")

    def is_prompt(entry):
        content = entry.get("message", {}).get("content")
        return entry.get("type") == "user" and not (
            isinstance(content, list) and any(b.get("type") == "tool_result" for b in content))

    chain, uuid = set(), order[-1] if order else None
    while uuid and uuid in entries and uuid not in chain:
        chain.add(uuid)
        uuid = parent(entries[uuid])
    # Parallel tool calls fan out from the chain; keep those side entries too,
    # but not anything under a prompt that is off the chain (an abandoned branch).
    kept = set(chain)
    for u in order:
        if u not in kept and parent(entries[u]) in kept and not is_prompt(entries[u]):
            kept.add(u)
    return [entries[u] for u in order if u in kept]


def logged_turns(log_path, session):
    """Turn numbers of this session already written to the log."""
    if not log_path or not os.path.isfile(log_path):
        return set()
    with open(log_path, encoding="utf-8") as f:
        return {int(n) for n in re.findall(
            r"<!-- session: %s turn: (\d+) -->" % re.escape(session), f.read())}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("session_id", nargs="?", default="")
    parser.add_argument("--log", default="")
    parser.add_argument("--limit", type=int, default=0)
    opts = parser.parse_args()
    root = project_root()
    path = find_transcript(transcript_dir(root), opts.session_id)
    turns, commands, current, in_save = [], [], None, False
    questions, edits = {}, {}

    def finish():
        if current is None:
            return
        blocks = current.pop("blocks")
        last_tool = max((i for i, b in enumerate(blocks) if b[0] == "tool"), default=-1)
        reply = "\n\n".join(b[1].strip() for b in blocks[last_tool + 1:] if b[0] == "text").strip()
        if not reply:  # the turn ended on a tool call: keep the last text written
            texts = [b[1].strip() for b in blocks if b[0] == "text"]
            reply = texts[-1] if texts else ""
        current["reply"] = reply
        current["reply_lines"] = len(reply.splitlines())
        current["reply_has_code"] = bool(re.search(r"^\s*(```|~~~)", reply, re.M))
        current["reply_has_table"] = bool(re.search(r"^\s*\|.*\|\s*$", reply, re.M))
        current["long"] = (current["reply_lines"] > MAX_REPLY_LINES or current["reply_has_code"]
                           or current["reply_has_table"])
        current["prompt_fence"] = fence_for(current["prompt"])
        current["reply_fence"] = fence_for(reply)
        turns.append(current)

    entries = active_branch(path)
    # A skill invoked as a slash command (e.g. /speckit-implement) is a prompt, not a local
    # command: its command entry is followed by an isMeta entry that injects the skill body.
    skill_invocations = {
        entry.get("parentUuid") for entry in entries
        if entry.get("type") == "user" and entry.get("isMeta")
        and message_text(entry).startswith(SKILL_BODY_PREFIX)}

    for entry in entries:
        if entry.get("type") not in ("user", "assistant"):
            continue
        content = entry.get("message", {}).get("content")

        if entry["type"] == "assistant":
            if current is None or in_save or not isinstance(content, list):
                continue
            for b in content:
                if b.get("type") == "text":
                    current["blocks"].append(("text", b["text"]))
                elif b.get("type") == "tool_use":
                    current["blocks"].append(("tool", b.get("name")))
                    if b.get("name") == "AskUserQuestion":
                        questions[b["id"]] = (current, b.get("input", {}).get("questions", []))
                    elif b.get("name") in EDIT_TOOLS:
                        target = b.get("input", {})
                        target = target.get("file_path") or target.get("notebook_path")
                        if target:
                            inside = os.path.abspath(target).startswith(root + os.sep)
                            edits[b["id"]] = (current, os.path.relpath(target, root)
                                              if inside else target)
            continue

        if entry.get("isMeta") or entry.get("isCompactSummary"):
            continue
        if isinstance(content, list):
            texts = []
            for b in content:
                if b.get("type") == "tool_result":
                    tid = b.get("tool_use_id")
                    if tid in questions:
                        turn, qs = questions.pop(tid)
                        answers = (entry.get("toolUseResult") or {}).get("answers")
                        turn["clarifications"].append(
                            {"questions": qs, "answers": answers or result_text(b)})
                    elif tid in edits:
                        turn, rel = edits.pop(tid)
                        if not b.get("is_error") and rel not in turn["edited_files"]:
                            turn["edited_files"].append(rel)
                elif b.get("type") == "text":
                    texts.append(b["text"])
                elif b.get("type") == "image":
                    texts.append("[image]")
            if not texts:
                continue
            text = "\n".join(texts)
        else:
            text = content or ""

        if text.startswith("<local-command-caveat>"):
            continue
        if "<command-name>" in text:
            name = tag(text, "command-name")
            if name == SAVE_COMMAND:
                finish()
                current, in_save = None, True
                continue
            args = tag(text, "command-args")
            command = (name + " " + args).strip()
            if entry.get("uuid") not in skill_invocations:
                commands.append({"command": command, "output": ""})
                continue
            # The prompt is only the command and its arguments; the injected skill body (the
            # isMeta entry after it) is skipped above and never logged.
            text = command
        if text.startswith("<local-command-stdout>") or text.startswith("<bash-stdout>"):
            output = tag(text, "local-command-stdout") or tag(text, "bash-stdout")
            if commands:
                commands[-1]["output"] = output
            elif turns or current:
                target = current or turns[-1]
                if target["commands_after"]:
                    target["commands_after"][-1]["output"] = output
            continue
        if text.startswith("<bash-input>"):
            commands.append({"command": "! " + tag(text, "bash-input"), "output": ""})
            continue
        if text.startswith("<bash-stderr>") or text.startswith("<system-reminder>"):
            continue

        # A real prompt. The same prompt sent twice in a row with no reply is logged once.
        if current is not None and current["prompt"] == text and not current["blocks"]:
            continue
        finish()
        in_save = False
        current = {"date": local_date(entry.get("timestamp")), "prompt": text,
                   "commands_before": commands, "commands_after": [],
                   "clarifications": [], "edited_files": [], "blocks": []}
        commands = []

    finish()
    if commands and turns:  # commands run after the last prompt
        turns[-1]["commands_after"].extend(commands)
    for number, turn in enumerate(turns, 1):
        turn["turn"] = number
    session = os.path.splitext(os.path.basename(path))[0]
    done = logged_turns(opts.log, session)
    turns = [t for t in turns if t["turn"] not in done]
    remaining = 0
    if opts.limit > 0 and len(turns) > opts.limit:
        remaining = len(turns) - opts.limit
        turns = turns[:opts.limit]
    json.dump({"session_id": session, "transcript": path, "turns": turns,
               "remaining": remaining},
              sys.stdout, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main()
