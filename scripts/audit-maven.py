#!/usr/bin/env python3
"""Relata avisos públicos para as versões resolvidas pelo Maven."""
import concurrent.futures
import json
import os
from pathlib import Path
import re
import sys
from urllib.parse import urlencode
from urllib.request import Request, urlopen


def advisories(package):
    ga, version = package
    headers = {"Accept": "application/vnd.github+json", "User-Agent": "kady-dependency-audit"}
    if token := os.getenv("GITHUB_TOKEN"):
        headers["Authorization"] = f"Bearer {token}"
    url = "https://api.github.com/advisories?" + urlencode({
        "ecosystem": "maven", "affects": f"{ga}@{version}", "per_page": 100,
    })
    matches = []
    while url:
        with urlopen(Request(url, headers=headers), timeout=20) as response:
            matches.extend(advisory for advisory in json.load(response)
                           if any(entry["package"]["name"] == ga for entry in advisory["vulnerabilities"]))
            next_page = re.search(r'<([^>]+)>; rel="next"', response.headers.get("Link", ""))
            url = next_page[1] if next_page else None
            if url and not url.startswith("https://api.github.com/advisories?"):
                raise ValueError("URL de paginação inesperada")
    return matches


def main():
    lines = Path(sys.argv[1]).read_text().splitlines()
    packages = set()
    for line in lines:
        # dependency:list produz group:artifact:type[:classifier]:version:scope
        coordinate = line.strip().split()[0] if line.strip() else ""
        parts = coordinate.split(":")
        if len(parts) in (5, 6) and parts[-1] in {"compile", "runtime"}:
            packages.add((":".join(parts[:2]), parts[-2]))
    if not packages:
        sys.exit("Nenhuma dependência de runtime encontrada no inventário do Maven")
    ordered = sorted(packages)
    count = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
        for (ga, version), results in zip(ordered, executor.map(advisories, ordered), strict=True):
            for advisory in results:
                print(f"{ga}@{version} {advisory['severity']} {advisory['html_url']}")
                count += 1
    print(f"{len(ordered)} coordenadas verificadas, {count} ocorrências de avisos por coordenada")


if __name__ == "__main__":
    main()
