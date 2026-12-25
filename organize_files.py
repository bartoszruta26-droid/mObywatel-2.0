#!/usr/bin/env python3
# SPDX-License-Identifier: EUPL-1.2
# SPDX-FileCopyrightText: 2025-2026 Damian Fajfer <damian@fajfer.org>
"""Restore directory structure from filenames containing '__' separators.

The organizer never writes outside the resolved output directory and refuses
to overwrite existing files. Files beginning with '_' or '.' are skipped.
"""

import shutil
import sys
from pathlib import Path


def _safe_relative_path(filename: str) -> Path:
    """Convert an encoded filename to a safe relative path."""
    if not filename or "\x00" in filename:
        raise ValueError(f"Unsafe encoded path: {filename!r}")

    parts = filename.split("__") if "__" in filename else [filename]
    if not parts or any(
        part in ("", ".", "..")
        or "/" in part
        or "\\" in part
        or ":" in part
        for part in parts
    ):
        raise ValueError(f"Unsafe encoded path: {filename!r}")

    relative = Path(*parts)
    if relative.is_absolute() or relative.drive:
        raise ValueError(f"Absolute paths are not allowed: {filename!r}")
    return relative


def _preflight_path(path: Path) -> str:
    """Display a selected directory without splitting the diagnostic."""
    value = str(path)
    return value if value.isprintable() else repr(value)


def organize_files(source_dir: str = ".", output_dir: str = "organized") -> dict:
    """Copy source files into output_dir, rejecting traversal and collisions."""
    if source_dir == "":
        raise ValueError("Source directory must not be empty.")
    if output_dir == "":
        raise ValueError("Output directory must not be empty.")
    source_path = Path(source_dir).resolve()
    output_path = Path(output_dir).resolve()

    if not source_path.exists():
        raise NotADirectoryError(f"Source directory does not exist: {_preflight_path(source_path)}")
    if not source_path.is_dir():
        raise NotADirectoryError(f"Source path is not a directory: {_preflight_path(source_path)}")

    if source_path == output_path:
        raise ValueError("Source and output directories must be different.")

    try:
        source_entries = sorted(source_path.iterdir())
    except OSError as exc:
        raise OSError(f"Could not list source directory {_preflight_path(source_path)}: {exc}") from exc

    if output_path.exists() and not output_path.is_dir():
        raise NotADirectoryError(f"Output path is not a directory: {_preflight_path(output_path)}")

    try:
        output_path.mkdir(parents=True, exist_ok=True)
    except OSError as exc:
        raise OSError(f"Could not prepare output directory {_preflight_path(output_path)}: {exc}") from exc
    processed = 0
    skipped = 0

    for source_file in source_entries:
        if source_file.name.startswith(("_", ".")):
            skipped += 1
            continue
        try:
            regular = not source_file.is_symlink() and source_file.is_file()
        except OSError as exc:
            raise OSError(
                f"Could not inspect source file {source_file.name!r}: {exc}."
                f" Files fully copied before failure: {processed}."
            ) from exc
        if not regular:
            skipped += 1
            continue

        try:
            relative_path = _safe_relative_path(source_file.name)
        except ValueError as exc:
            raise ValueError(f"{exc}. Files fully copied before failure: {processed}.") from exc
        try:
            target_path = (output_path / relative_path).resolve()
        except (OSError, RuntimeError) as exc:
            detail = str(exc)
            if not detail.isprintable():
                detail = repr(detail)
            raise OSError(
                f"Could not resolve destination for source file {source_file.name!r}: {detail}."
                f" Files fully copied before failure: {processed}."
            ) from exc

        try:
            target_path.relative_to(output_path)
        except ValueError as exc:
            raise ValueError(
                f"Refusing to write outside output directory: {source_file.name!r}"
            ) from exc

        try:
            target_path.parent.mkdir(parents=True, exist_ok=True)
        except (FileExistsError, NotADirectoryError) as exc:
            parent = str(target_path.parent)
            display_parent = parent if parent.isprintable() else repr(parent)
            raise NotADirectoryError(
                f"A file blocks creation of the destination directory: {display_parent}"
                f". Source file: {source_file.name!r}."
                f" Files fully copied before failure: {processed}."
            ) from exc
        except OSError as exc:
            raise OSError(
                f"Could not prepare destination directory {target_path.parent}"
                f" for source file {source_file.name!r}: {exc}."
                f" Files fully copied before failure: {processed}."
            ) from exc
        if target_path.exists() or target_path.is_symlink():
            target_kind = "directory" if target_path.is_dir() else "file"
            target = str(target_path)
            display_target = target if target.isprintable() else repr(target)
            raise FileExistsError(
                f"Refusing to overwrite existing {target_kind}: {display_target}"
                f". Files fully copied before failure: {processed}."
            )

        try:
            shutil.copy2(source_file, target_path)
        except OSError as exc:
            raise OSError(
                f"Could not copy {source_file.name!r} to {relative_path.as_posix()!r}: {exc}"
                f". Files fully copied before failure: {processed}."
                f" Check {str(target_path)!r} for an incomplete copy before retrying."
            ) from exc
        processed += 1

    return {"processed": processed, "skipped": skipped, "output": str(output_path)}


def main() -> int:
    usage = "Usage: organize_files.py [--] [source_dir] [output_dir]"
    arguments = sys.argv[1:]
    if arguments in (["-h"], ["--help"]):
        print(usage)
        print("Copy files from the current working directory by default.")
        print("The default output is ./organized in that directory, even with an explicit source.")
        print("Double underscores separate folders: a__b.txt becomes a/b.txt.")
        print("Only top-level regular files are copied; names starting with . or _ are skipped.")
        print("If a target path already exists, the run stops. Earlier completed copies remain in place.")
        print("Use -- before a path named -h or --help; ./--help also works.")
        return 0
    if arguments[:1] == ["--"]:
        if len(arguments) == 1:
            print(usage, file=sys.stderr)
            return 2
        arguments = arguments[1:]
    if len(arguments) > 2:
        print(usage, file=sys.stderr)
        return 2

    source_dir = arguments[0] if len(arguments) > 0 else "."
    output_dir = arguments[1] if len(arguments) > 1 else "organized"
    try:
        result = organize_files(source_dir, output_dir)
    except KeyboardInterrupt:
        print("Interrupted. Check the output before retrying; completed copies "
              "remain and the current copy may be incomplete.", file=sys.stderr)
        return 130
    except (OSError, ValueError) as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 1

    print(f"Processed: {result['processed']}; skipped: {result['skipped']}")
    output = result["output"]
    # Preserve the actual path but keep the console summary on one line.
    print(f"Output: {output if output.isprintable() else repr(output)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
