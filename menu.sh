#!/usr/bin/env bash
# ClassVoice helper menu. Run:  ./menu.sh
# Every action that changes something asks you to type "yes" first. Nothing is ever force-pushed.
set -u
cd "$(dirname "$0")" || exit 1
REPO_URL="https://github.com/pavanbr041207-droid/FeedBack_ClassVoice.git"

bold()  { printf '\033[1m%s\033[0m\n' "$1"; }
say()   { printf '%s\n' "$1"; }
pause() { printf '\nPress Enter to return to the menu... '; read -r _ || true; }
confirm() { printf '%s (type yes): ' "$1"; read -r ans || return 1; [ "$ans" = "yes" ]; }
is_git()  { git rev-parse --is-inside-work-tree >/dev/null 2>&1; }
branch()  { git rev-parse --abbrev-ref HEAD 2>/dev/null || echo "(no commits yet)"; }

staged_secrets() {
  git diff --cached -U0 | grep -E '^\+' | grep -E \
    -e 'BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY' \
    -e 'AKIA[0-9A-Z]{16}' \
    -e 'ghp_[A-Za-z0-9]{30,}' \
    -e '(password|secret|token|api[_-]?key)[[:space:]]*[:=][[:space:]]*["'"'"']?[A-Za-z0-9/+]{20,}' \
    >/dev/null
}

apply_patch() {
  local dl="$HOME/Downloads" zip nb=""
  zip="$(ls -t "$dl"/ClassVoice_*patch*.zip 2>/dev/null | head -1)"
  if [ -z "$zip" ]; then
    say "No ClassVoice_*patch*.zip found in $dl"
    printf 'Full path of a patch ZIP (blank to cancel): '; read -r zip || return
    [ -z "$zip" ] && return
  fi
  [ -f "$zip" ] || { say "File not found: $zip"; return; }
  say "Patch file: $zip"
  unzip -l "$zip" | tail -1
  if is_git; then
    say "Current branch: $(branch)"
    printf 'New branch name for this patch (blank = stay on current): '; read -r nb || nb=""
  fi
  confirm "Apply this patch now?" || { say "Cancelled."; return; }
  if [ -n "$nb" ]; then
    git checkout -b "$nb" || { say "Could not create branch. Stopped."; return; }
  fi
  unzip -o -q "$zip" -d . || { say "unzip failed. Stopped."; return; }
  find src scripts docs -type f -exec touch {} + 2>/dev/null
  chmod +x scripts/*.sh menu.sh 2>/dev/null
  rm -rf target
  say "Patch applied, timestamps refreshed, old build output removed."
  say "Next: choose 2 (run all checks)."
}

run_checks() {
  say "Tip: close VS Code first, or keep its Java auto-build off."
  ./scripts/check.sh
}

start_app() {
  say "Starting ClassVoice. Stop it with Ctrl+C (you will come back to this menu)."
  say "Open http://localhost:8080/login"
  say "First time on this machine? Open http://localhost:8080/setup and use the token printed below."
  trap 'echo' INT
  ./scripts/run-dev.sh
  trap - INT
}

push_branch() {
  is_git || { say "Not a git repository yet. Run:  git init -b main"; return; }
  local b msg a
  b="$(branch)"
  if ! git remote get-url origin >/dev/null 2>&1; then
    say "No 'origin' remote yet."
    confirm "Add origin $REPO_URL ?" || return
    git remote add origin "$REPO_URL" || return
  fi
  say "Branch: $b"
  say "Remote: $(git remote get-url origin)"
  git status --short
  if [ -n "$(git status --porcelain)" ]; then
    confirm "Uncommitted changes found. Commit all of them first?" || { say "Cancelled."; return; }
    printf 'Commit message: '; read -r msg || msg=""
    [ -z "$msg" ] && msg="chore: update"
    git add -A
    if staged_secrets; then
      git reset -q
      say "Possible secret found in the changes. Nothing was committed. Inspect with: git diff"
      return
    fi
    git commit -q -m "$msg" || { say "Commit failed."; return; }
    say "Committed."
  fi
  if [ "$b" = "main" ]; then
    printf 'You are on main. Type PUSH-MAIN to push it: '; read -r a || a=""
    [ "$a" = "PUSH-MAIN" ] || { say "Cancelled."; return; }
  fi
  confirm "Push branch '$b' to GitHub?" || { say "Cancelled."; return; }
  git push -u origin "$b"
}

make_bundle() {
  mkdir -p dist
  local ts b out
  ts="$(date +%Y%m%d-%H%M%S)"
  b="$(branch | tr '/' '-' | tr -d '()' | tr ' ' '-')"
  out="dist/ClassVoice_${b}_${ts}"
  zip -r -q "${out}.zip" . -x "target/*" "data/*" "logs/*" "dist/*" ".git/*" ".env" ".env.local" ".DS_Store" ".idea/*" \
    || { say "zip failed."; return; }
  say "ZIP:    ${out}.zip"
  if is_git && git rev-parse HEAD >/dev/null 2>&1; then
    if git bundle create "${out}.bundle" --all >/dev/null 2>&1; then say "Bundle: ${out}.bundle"; else say "Bundle failed."; fi
  else
    say "No commits yet: Git bundle skipped."
  fi
  say "The ZIP leaves out the local database (data/), build output and secrets."
}

reset_db() {
  say "This deletes the local development database (folder: data/)."
  say "You will have to create the admin again at /setup."
  confirm "Delete the local database?" || { say "Cancelled."; return; }
  rm -rf data
  say "Local database deleted."
}

show_status() {
  java -version 2>&1 | head -1
  mvn -v 2>/dev/null | head -1
  if is_git; then
    say "Branch: $(branch)"
    git log --oneline -3 2>/dev/null
    say "Changed files:"
    git status --short | head -20
  else
    say "Not a git repository yet."
  fi
  if [ -d data ]; then say "Local database: present"; else say "Local database: none (setup needed)"; fi
  local latest
  latest="$(ls -t logs/check-*.log 2>/dev/null | head -1)"
  [ -n "$latest" ] && say "Latest check log: $latest"
  return 0
}

main() {
  while true; do
    echo
    bold "=========== ClassVoice ==========="
    echo "Branch: $(branch)"
    echo "1) Apply patch ZIP from Downloads"
    echo "2) Run all checks (build + tests + secret scan)"
    echo "3) Start the app (http://localhost:8080)"
    echo "4) Push current branch to GitHub (asks yes first)"
    echo "5) Make ZIP + Git bundle"
    echo "6) Reset local database (asks yes first)"
    echo "7) Show status"
    echo "8) Quit"
    printf 'Choose 1-8: '
    read -r choice || exit 0
    case "$choice" in
      1) apply_patch; pause ;;
      2) run_checks; pause ;;
      3) start_app; pause ;;
      4) push_branch; pause ;;
      5) make_bundle; pause ;;
      6) reset_db; pause ;;
      7) show_status; pause ;;
      8) exit 0 ;;
      *) say "Choose a number from 1 to 8." ;;
    esac
  done
}

{ main; exit 0; }
