# The factory definition, version 2

This page tells only what is new and different in version 2 of the [factory definition](factory-definition.md).
All the other rules of that page apply to the two versions.

Version 2 changes one thing: how the state with the action `coding` selects its prompt.

- In version 1, the worker selects `implement`, `fix`, `resume`, or `continue` with a fixed rule.
- In version 2, `factory.yaml` gives a prompt for each move to the `coding` state.

Version 1 continues to work, and you do not have to change your definition. The built-in definition and the
command `create` use version 1.

## 1. The version

The first line of `factory.yaml` is `version: 2`.

## 2. The prompts of `coding`

The name of a prompt is the source state, a dot, and the event:

```yaml
    implement:
      action:
        type: coding
        prompts:
          new-session: prompts/implement.md
          build.failed: prompts/fix.md
          review.rejected: prompts/fix.md
          merge.conflict: prompts/fix.md
          implement.conflict-left: prompts/fix.md
          live.continue: prompts/continue.md
```

For example, `build.failed` is the prompt when the state `build` sends the issue here with the event `failed`.
Two names can have the same file. You can also give each move its own file.

These names have a special rule:

| Name | When the agent gets the prompt |
|---|---|
| `new-session` | The agent has no session yet. This name is always necessary. See section 3. |
| `<enter state>.continue` | After a live conversation. Then the pending prompt follows, if it is not `new-session`. |
| `<state>.limit` | The state is at its `limit`, and the `then` of this limit is the `coding` state. |

These moves have no name, and the loader refuses one:

- **From the start state.** The agent then always has a new session, so it gets `new-session`.
- **From the block state.** The agent gets the pending prompt again.
- **To `previous`, from a state that waits for you.** The agent gets the pending prompt again. An example is
  `approved: previous` of the state `text-changed`.
- **From the enter state, with an event other than `continue`.** The agent gets the pending prompt again.

The names `implement`, `fix`, `resume`, and `continue` of version 1 do not exist in version 2.

## 3. A new session

The first session of the agent is a new session. The agent can also get a new session later, for example when the
issue has a new assignee, or when this machine has no worktree of the issue. The new agent does not know the issue.
Thus it always gets the prompt `new-session`, also when the build failed or a review rejected the change.

In version 1, this agent does not get the findings. In version 2, it gets them with `{{findings}}`.

## 4. The placeholders

Each prompt of `coding` can use these two placeholders:

| Placeholder | Value |
|---|---|
| `{{issue}}` | The title and the text of the issue. |
| `{{findings}}` | The findings of the action that sent the issue back. It is empty when the work starts. |

Write `{{findings}}` in the prompt of `new-session`. The prompt `implement.md` of the jar does not have it. For
example, add these lines after `{{issue}}`:

```text
The findings of the last action follow. There is no text when there are none.
{{findings}}
```

Without `{{findings}}` in a prompt, the agent does not get the findings. The loader does not check this.

## 5. The rules of the loader

Rule 11 is different for the state with the action `coding`: it has one prompt for each move to it, and no other
prompt. The messages are:

- `factory.yaml: the state implement needs the prompt build.failed, because the state build goes to it with the event failed`
- `factory.yaml: the state implement has the prompt build.passed, but no move uses it`

When you change the name of a state, also change the names of its prompts.

## 6. The log events and the status comment

The field `prompt` of the [log event](events.md) `action-end` has the new name, for example `build.failed`. The
status comment keeps the same name for the pending prompt.

## 7. Change a definition from version 1 to version 2

1. Update the worker on each machine. An earlier worker refuses version 2.
2. Set `version: 2`.
3. Change `implement` to `new-session`.
4. Change `continue` to `<enter state>.continue`, for example `live.continue`.
5. Replace `fix` and `resume` with one name for each move to the `coding` state. The loader names each missing
   prompt.
6. Add `{{findings}}` to the prompt of `new-session`.

The issues in work keep their version of the definition. When a blocked issue
[continues with the current definition](factory-definition.md#continue-with-the-current-definition), its pending
prompt can have a name of the other version. The agent then gets the prompt for the full task.

## 8. A complete example

This is the default workflow in version 2:

```yaml
version: 2
workflow:
  start: prepare
  on-any-state: { block: blocked, enter: live, issue-text-changed: text-changed }
  states:
    prepare:
      column: in-progress
      action: { type: prepare }
      on: { done: implement }
    implement:
      column: in-progress
      action:
        type: coding
        prompts:
          new-session: prompts/implement.md
          build.failed: prompts/fix.md
          review.rejected: prompts/fix.md
          merge.conflict: prompts/fix.md
          implement.conflict-left: prompts/fix.md
          live.continue: prompts/continue.md
      limit: { entries: 3, then: blocked }
      on:
        changed: build
        no-change: blocked
        question: live
        conflict-left: implement
        failed: blocked
    build:
      column: in-progress
      action: { type: build }
      on: { passed: review, failed: implement }
    review:
      column: in-review
      action:
        type: reviews
        prompts:
          correctness: prompts/review-correctness.md
          security: prompts/review-security.md
          architecture: prompts/review-architecture.md
          quality: prompts/review-quality.md
      limit: { entries: 10, then: blocked }
      on: { approved: risk, rejected: implement }
    risk:
      column: in-review
      action: { type: risk, prompts: { risk: prompts/risk.md } }
      on: { assessed: merge }
    merge:
      column: in-review
      action: { type: merge-gate, mode: risk }
      on:
        merged: done
        needs-approval: waits-for-approval
        needs-new-reviews: build
        conflict: implement
        factory-changed: factory-change-approval
    waits-for-approval:
      column: waits-for-you
      action: { type: approval }
      on: { approved: merge }
    factory-change-approval:
      column: waits-for-you
      action: { type: approval }
      on: { approved: merge }
    text-changed:
      column: waits-for-you
      action: { type: approval }
      on: { approved: previous }
    live:
      column: waits-for-you
      action: { type: conversation }
      on: { continue: previous, changed: build }
    blocked:
      column: blocked
      on: { continue: previous }
    done:
      column: done
      action: { type: finish }
build:
  command: ./mvnw verify
  environment: { LANG: C.UTF-8 }
claude:
  allowed-tools: [Read, Edit, Write, Glob, Grep, "Bash(git status*)", "Bash(git diff*)", "Bash(git log*)",
                  "Bash(git show*)", "Bash(./mvnw *)", "Bash(mvn *)"]
merge:
  target-branch: main
repositories: []
```
