#!/usr/bin/env python3
"""Sends a signed AAB to Google Play (Android Publisher API v3).

Usage: PLAY_TOKEN=... play_upload.py file.aab <versionCode> <versionName> <internal|library> docs/release-notes.md
       play_upload.py --notes docs/release-notes.md   (only checks and prints the Play notes)
"internal" releases the version on the internal testing track; "library" only stores the bundle in the
app's library, to be picked in Play Console, and changes no track.
If Play already has that versionCode the file is not sent again: only the track changes.
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request

PACKAGE = "com.pt2vhf.sondefinder"
HOST = "https://androidpublisher.googleapis.com"
BASE = f"{HOST}/androidpublisher/v3/applications/{PACKAGE}/edits"
UPLOAD = f"{HOST}/upload/androidpublisher/v3/applications/{PACKAGE}/edits"
TRACKS = ("internal",)  # Production is left out on purpose.
LIBRARY = "library"  # Stores the bundle only: no track changes, so nothing reaches testers.
HEADING = re.compile(r"^.*Google Play.*\(([a-z]{2}-[A-Z]{2})\):\s*$")


def play_notes(path):
    """Release notes per language, from the "... Google Play ... (pt-BR):" sections of the notes file."""
    notes, language = {}, None
    with open(path, encoding="utf-8") as file:
        for line in file:
            heading = HEADING.match(line)
            if heading:
                language = heading.group(1)
                notes[language] = []
            elif language:
                notes[language].append(line)
    notes = {language: "".join(lines).strip() for language, lines in notes.items()}
    if "pt-BR" not in notes:
        sys.exit(f'::error::{path} has no "... Google Play ... (pt-BR):" section.')
    for language, text in notes.items():
        if not 0 < len(text) <= 500:
            sys.exit(f"::error::The {language} notes have {len(text)} characters; Play takes 1 to 500.")
    return notes


def call(method, url, body=None, content_type="application/json"):
    data = json.dumps(body).encode() if isinstance(body, dict) else body
    request = urllib.request.Request(url, data=data, method=method, headers={
        "Authorization": "Bearer " + os.environ["PLAY_TOKEN"], "Content-Type": content_type})
    try:
        with urllib.request.urlopen(request, timeout=300) as response:
            return json.loads(response.read() or b"{}")
    except urllib.error.HTTPError as error:
        sys.exit(f"::error::Google Play answered {error.code} to {method}: {error.read().decode(errors='replace')}")


def main():
    if sys.argv[1] == "--notes":
        for language, text in play_notes(sys.argv[2]).items():
            print(f"[{language}] {len(text)} characters\n{text}\n")
        return
    aab, code, name, track, notes_file = sys.argv[1:]
    if track != LIBRARY and track not in TRACKS:
        sys.exit(f"::error::Track not allowed: {track}")
    notes = None if track == LIBRARY else play_notes(notes_file)

    edit = call("POST", BASE, {})["id"]
    bundles = call("GET", f"{BASE}/{edit}/bundles").get("bundles", [])
    if any(str(bundle["versionCode"]) == code for bundle in bundles):
        print(f"versionCode {code} is already on Play; reusing it.")
        if track == LIBRARY:
            return
    else:
        with open(aab, "rb") as file:
            sent = call("POST", f"{UPLOAD}/{edit}/bundles?uploadType=media", file.read(), "application/octet-stream")
        if str(sent["versionCode"]) != code:
            sys.exit(f"::error::The AAB has versionCode {sent['versionCode']}, expected {code}.")
        print(f"AAB sent: versionCode {code}, SHA-256 {sent['sha256']}")
    if track == LIBRARY:
        call("POST", f"{BASE}/{edit}:commit")
        print(f"Version {name} ({code}) stored in the app's library; no track was changed.")
        return
    call("PUT", f"{BASE}/{edit}/tracks/{track}", {"track": track, "releases": [{
        "name": f"{code} ({name})", "versionCodes": [code], "status": "completed",
        "releaseNotes": [{"language": language, "text": text} for language, text in notes.items()]}]})
    call("POST", f"{BASE}/{edit}:commit")
    print(f"Version {name} ({code}) released on the {track} track.")


if __name__ == "__main__":
    main()
