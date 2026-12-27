---
name: save-conversation
description: Append the current Claude Code session (or another session given by its id) to docs/llm-conversations/conversation.md. Run only when the user types /save-conversation, at the end of a session.
argument-hint: "[session-id]"
disable-model-invocation: true
---

# Save the conversation

Append this session to `docs/llm-conversations/conversation.md`. Existing content is never changed or removed: new entries only go at the end.

## 1. Extract the session

Which session to save:

- By default, this session: `${CLAUDE_SESSION_ID}`.
- If the user typed a session id after the command (`$ARGUMENTS`), that session instead. It can be a session started from another folder, such as a design session; the script finds it in any project's transcripts.

From the project root, run, with `<id>` being the session chosen above:

```bash
python3 -I .claude/skills/save-conversation/extract_session.py <id> --log docs/llm-conversations/conversation.md --limit 20
```

The script reads the session's transcript and prints JSON: `session_id`, `remaining` and a list of `turns`. It already leaves out the turns of that session that are in the log, and returns at most 20 of the rest; `remaining` says how many are still left after them. Each turn has:

- `turn`: its number in the session, from 1
- `date`: the local date of the prompt (YYYY-MM-DD)
- `prompt`: the user's message, exactly as typed
- `commands_before` / `commands_after`: local commands (such as `/effort`) run before this prompt, or after the last one, each with its `output`
- `clarifications`: questions Claude asked (with their options) and the user's `answers`
- `reply`: Claude's final answer to the prompt
- `long`: true when the reply is over 10 lines or contains a code block or a table
- `edited_files`: files Claude edited or created in that turn
- `prompt_fence` / `reply_fence`: the backtick fence to wrap each text in

The `/save-conversation` run itself is not included, nor is the automatic summary written when a session is compacted. If the script fails, stop and tell the user. Never rebuild the log from memory.

## 2. Work out what is new

Each log entry starts with a marker like `<!-- session: <session_id> turn: <n> -->`, and the script uses it to skip what is already logged. If `turns` is empty, say that nothing is new and stop.

## 3. Write each new turn

If the log is empty or missing, start it with:

```markdown
# LLM Conversation Log

Conversations with Claude Code while building the portfolio management service, oldest first.
```

Then add one entry per new turn, in order:

````markdown
---

<!-- session: <session_id> turn: <n> -->
## <date> · <title>

### Local commands

- `<command>`: <output>

### Prompt

<prompt_fence>text
<prompt>
<prompt_fence>

### Clarification

**Claude asked:** <question>

- **<option label>:** <option description>

**User answered:** <answer>

### Reply

<reply_fence>markdown
<reply>
<reply_fence>
````

Rules for each part:

- **Title**: a few words on what the prompt asked, in the prompt's language.
- **Local commands**: only if `commands_before` has any. Put `commands_after` in the same format under the last entry, as `### Local commands (after the last prompt)`.
- **Prompt**: always verbatim, in its original language. Don't fix typos, translate, trim or reformat it.
- **Clarification**: only if the turn has questions. Repeat the block for each question. Copy the questions, options and answers as they are, including free-text answers.
- **Reply**:
  - If `long` is false, copy the reply verbatim inside the fence.
  - If `long` is true, use the heading `### Reply (summary)` instead, followed by a summary of at most 10 lines (sentences or bullets) in the prompt's language: what Claude did, found or decided. Don't add anything that isn't in the reply. Then add:

    ```markdown
    **Files edited**

    - `<path>`: <one-line description of the change, in the prompt's language>
    ```

  - Whether the reply is long or short, add **Files edited** whenever `edited_files` has any.
  - If `reply` is empty (an interrupted turn), write `_(No reply: the turn was interrupted.)_`.
- **Escaping**: Markdown renders raw HTML, so text like `<title>` outside a fence is read as an HTML tag and can hide the rest of the file. In everything written outside the fences (titles, local commands, clarification questions, options and answers, summaries and the Files edited list), write `<` as `&lt;` and `>` as `&gt;`, except inside inline code (`` `...` ``), which already shows them as typed. Text inside the prompt and reply fences stays verbatim. The `<!-- session: ... -->` marker is the only raw HTML allowed.

## 4. Append

Write the new entries to a temporary file in the scratchpad, then append it with `cat <temp-file> >> docs/llm-conversations/conversation.md`. Never use Write or Edit on the log itself: both could change content that is already there.

Before appending, check the prompts for anything that looks like a secret (an API key, token or password). If there is one, ask the user whether to log it as typed or with that part replaced by `[redacted]`.

## 5. Repeat until done

If `remaining` was greater than 0, run step 1 again with the same id: the turns just appended are now skipped, so the next batch follows. Repeat steps 1 to 4 until `remaining` is 0.

Don't commit. Finish with one line: the session saved, how many turns were appended, and the log's path.
