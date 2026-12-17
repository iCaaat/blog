#!/usr/bin/env python3
"""Migrate diary blobs exported from stored_files, preserving a rollback copy."""

import argparse
import hashlib
import shutil
import sys
import uuid
from pathlib import Path


def verify(path, size, sha256):
    if path.is_symlink() or not path.is_file() or path.stat().st_size != size:
        raise ValueError(f"Missing or incorrect size: {path}")
    with path.open("rb") as stream:
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    if digest.hexdigest() != sha256:
        raise ValueError(f"Checksum mismatch: {path}")


def copy_verified(source, destination, size, digest):
    temporary = destination.parent / (".migrate-" + str(uuid.uuid4()))
    try:
        shutil.copy2(source, temporary)
        verify(temporary, size, digest)
        temporary.replace(destination)
    finally:
        temporary.unlink(missing_ok=True)


def migrate(source, destination, archive):
    roots = [root.resolve() for root in (source, destination, archive)]
    for index, root in enumerate(roots):
        if any(root == other or root in other.parents or other in root.parents
               for other in roots[index + 1:]):
            raise ValueError("Storage and archive directories must be separate")
    if not source.is_dir():
        raise ValueError("Ordinary storage root does not exist")

    records = []
    for line in sys.stdin:
        key, size, sha256 = line.rstrip("\n").split("\t")
        if str(uuid.UUID(key)) != key or len(sha256) != 64 or any(c not in "0123456789abcdef" for c in sha256):
            raise ValueError("Unexpected storage key or checksum")
        records.append((key, int(size), sha256))

    # Check all referenced objects before copying or archiving any of them.
    for key, size, digest in records:
        old, new, saved = source / key, destination / key, archive / key
        candidates = [path for path in (old, new, saved) if path.exists() or path.is_symlink()]
        if not candidates:
            raise ValueError(f"No stored object for {key}")
        for path in candidates:
            verify(path, size, digest)

    destination.mkdir(parents=True, exist_ok=True)
    archive.mkdir(mode=0o700, parents=True, exist_ok=True)
    for key, size, digest in records:
        old, new, saved = source / key, destination / key, archive / key
        if not new.exists():
            copy_verified(old if old.exists() else saved, new, size, digest)
        verify(new, size, digest)

    # Archive the old objects only after every destination object has been verified.
    for key, size, digest in records:
        old, saved = source / key, archive / key
        if old.exists():
            if not saved.exists():
                copy_verified(old, saved, size, digest)
            old.unlink()
    print(f"Migrated {len(records)} diary images, originals archived")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Ordinary storage directory")
    parser.add_argument("destination", type=Path, help="Diary image directory")
    parser.add_argument("archive", type=Path, help="Private rollback directory")
    args = parser.parse_args()
    migrate(args.source, args.destination, args.archive)
