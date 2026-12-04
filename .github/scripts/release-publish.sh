#!/usr/bin/env bash
# Publishes the five loader and Minecraft targets defined below.
# Each loader gets its own Modrinth version and CurseForge file, so the download button
# is the jar for that loader. GitHub gets one release with all five attached.
# Usage:
#   release-publish.sh check-env
#   release-publish.sh check-catalog <versions.json> <types.json>
#   release-publish.sh classify <jars-dir> <version>
#   release-publish.sh upload <version> <changelog-file> <jars-dir>
set -euo pipefail

die() { echo "$1" >&2; exit 1; }

user_agent='MinecraftModDevelopmentMods/Villager-Market (release)'
# Fabric API on Modrinth. The loader itself is selected with the loaders field.
fabric_api='P7dR8mSH'
here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)

check_env() {
  local missing=()
  [[ -n "${MODRINTH_TOKEN:-}" ]] || missing+=(MODRINTH_TOKEN)
  [[ -n "${CURSEFORGE_TOKEN:-}" ]] || missing+=(CURSEFORGE_TOKEN)
  [[ -n "${MODRINTH_PROJECT_ID:-}" ]] || missing+=(MODRINTH_PROJECT_ID)
  [[ -n "${CURSEFORGE_PROJECT_ID:-}" ]] || missing+=(CURSEFORGE_PROJECT_ID)
  if [[ ${#missing[@]} -gt 0 ]]; then
    die "Missing ${missing[*]}. Tokens are repository secrets. Project ids are repository variables."
  fi
  [[ "$MODRINTH_PROJECT_ID" =~ ^[A-Za-z0-9]+$ ]] || die "MODRINTH_PROJECT_ID should be the id from the Modrinth project page"
  [[ "$CURSEFORGE_PROJECT_ID" =~ ^[0-9]+$ ]] || die "CURSEFORGE_PROJECT_ID should be the number from the CurseForge project page"
}

# Loader, Minecraft version, game JVM and Modrinth version suffix.
targets=(
  'Forge 1.12.2 8 1.12.2'
  'Forge 1.20.1 17 1.20.1'
  'NeoForge 1.21.1 21 1.21.1'
  'Fabric 26.3 25 26.3+fabric'
  'NeoForge 26.3 25 26.3+neoforge'
)

classify() {
  local dir=$1 version=$2 target loader game java suffix filename
  local -a matches
  jar_paths=()
  [[ -d "$dir" ]] || die "No jar directory at ${dir}"
  for target in "${targets[@]}"; do
    read -r loader game java suffix <<< "$target"
    filename="villagermarket-${loader,,}-${game}-${version}.jar"
    mapfile -t matches < <(find "$dir" -type f -name "$filename")
    [[ ${#matches[@]} -gt 0 ]] || die "Missing ${filename}"
    [[ ${#matches[@]} == 1 ]] || die "Two ${loader} ${game} jars named ${filename}"
    jar_paths+=("${matches[0]}")
  done
}

http_code() {
  local out=$1
  shift
  local code
  code=$(curl -sS -o "$out" -w "%{http_code}" "$@") || die "The request did not complete"
  printf '%s' "$code"
}

resolve_catalog() {
  local versions_file=$1 types_file=$2 target loader game java suffix ids
  catalog_ids=()
  for target in "${targets[@]}"; do
    read -r loader game java suffix <<< "$target"
    ids=$(python3 "$here/curseforge-version-ids.py" "$versions_file" "$types_file" "$game" "$loader" "Java $java")
    catalog_ids+=("$ids")
    echo "$loader $game (Java $java) -> $ids"
  done
}

modrinth_upload() {
  local version_number=$1 name=$2 loader=$3 game=$4 jar=$5
  local encoded code deps
  encoded=$(jq -nr --arg value "$version_number" '$value|@uri')
  code=$(http_code "$work/exists.json" \
    -H "User-Agent: ${user_agent}" \
    -H "Authorization: ${MODRINTH_TOKEN}" \
    "https://api.modrinth.com/v2/project/${MODRINTH_PROJECT_ID}/version/${encoded}")
  if [[ "$code" == 200 ]]; then
    echo "Modrinth ${version_number} already exists"
    return 0
  fi
  [[ "$code" == 404 ]] || {
    echo "Modrinth lookup for ${version_number} returned ${code}" >&2
    cat "$work/exists.json" >&2
    exit 1
  }
  if [[ "$loader" == fabric ]]; then
    deps="[{\"project_id\":\"${fabric_api}\",\"dependency_type\":\"required\"}]"
  else
    deps='[]'
  fi
  jq -n \
    --rawfile changelog "$notes" \
    --arg name "$name" \
    --arg version_number "$version_number" \
    --arg project_id "$MODRINTH_PROJECT_ID" \
    --arg version_type "$release_type" \
    --arg game "$game" \
    --arg loader "$loader" \
    --argjson dependencies "$deps" \
    '{
      name: $name,
      version_number: $version_number,
      changelog: $changelog,
      dependencies: $dependencies,
      game_versions: [$game],
      version_type: $version_type,
      loaders: [$loader],
      featured: true,
      project_id: $project_id,
      file_parts: ["jar"],
      primary_file: "jar",
      status: "listed",
      requested_status: "listed",
      environment: "client_and_server"
    }' > "$work/modrinth.json"
  code=$(http_code "$work/created.json" \
    -H "User-Agent: ${user_agent}" \
    -H "Authorization: ${MODRINTH_TOKEN}" \
    -F "data=<${work}/modrinth.json;type=application/json" \
    -F "jar=@${jar};filename=$(basename "$jar")" \
    https://api.modrinth.com/v2/version)
  [[ "$code" == 200 ]] || {
    echo "Modrinth upload of ${version_number} returned ${code}" >&2
    cat "$work/created.json" >&2
    exit 1
  }
  echo "Modrinth ${version_number} published ($(jq -r .id "$work/created.json"))"
}

curseforge_listed() {
  local file_name=$1 display=$2
  [[ "$files_listed" == yes ]] || return 1
  jq -e --arg file "$file_name" --arg display "$display" '
    def files:
      if type == "array" then .
      elif .data then .data
      elif .files then .files
      else [] end;
    files | any(.[]; .fileName == $file or .displayName == $display)
  ' "$work/files.json" >/dev/null
}

curseforge_upload() {
  local display=$1 loader=$2 jar=$3 game_versions=$4
  local code relations='null'
  if curseforge_listed "$(basename "$jar")" "$display"; then
    echo "CurseForge already has ${display}"
    return 0
  fi
  [[ "$loader" == Fabric ]] && relations='{"projects":[{"slug":"fabric-api","type":"requiredDependency"}]}'
  jq -n \
    --rawfile changelog "$notes" \
    --arg display "$display" \
    --arg release_type "$release_type" \
    --argjson game_versions "$game_versions" \
    --argjson relations "$relations" \
    '{
      changelog: $changelog,
      changelogType: "markdown",
      displayName: $display,
      gameVersions: $game_versions,
      releaseType: $release_type
    } + (if $relations == null then {} else {relations: $relations} end)' > "$work/curseforge.json"
  code=$(http_code "$work/uploaded.json" \
    -H "X-Api-Token: ${CURSEFORGE_TOKEN}" \
    -F "metadata=<${work}/curseforge.json;type=application/json" \
    -F "file=@${jar};filename=$(basename "$jar")" \
    "https://minecraft.curseforge.com/api/projects/${CURSEFORGE_PROJECT_ID}/upload-file")
  [[ "$code" == 200 ]] || {
    echo "CurseForge upload of ${display} returned ${code}" >&2
    cat "$work/uploaded.json" >&2
    exit 1
  }
  echo "CurseForge ${display} published ($(jq -r .id "$work/uploaded.json"))"
}

github_release() {
  local tag=$1
  shift
  if gh release view "$tag" >/dev/null 2>&1; then
    echo "GitHub release ${tag} already exists"
  else
    local -a args=(release create "$tag" --title "Villager Market ${tag#v}" --notes-file "$notes")
    [[ "$release_type" == release ]] || args+=(--prerelease)
    gh "${args[@]}"
  fi
  gh release upload "$tag" --clobber "$@"
  echo "GitHub release ${tag} has the jars"
}

upload() {
  local version=$1
  notes=$2
  local jars=$3 code loader game java suffix i target
  local -a catalog_ids=()
  check_env
  [[ -f "$notes" ]] || die "No changelog at ${notes}"
  [[ -n "${TAG:-}" ]] || die "TAG is missing"
  case "${RELEASE_TYPE:-}" in
    alpha|beta|release) release_type=$RELEASE_TYPE ;;
    *) die "RELEASE_TYPE has to be alpha, beta, or release" ;;
  esac
  classify "$jars" "$version"
  work=$(mktemp -d)
  trap 'rm -f "$work/"*.json; rmdir "$work"' EXIT

  code=$(http_code "$work/versions.json" \
    -H "X-Api-Token: ${CURSEFORGE_TOKEN}" \
    https://minecraft.curseforge.com/api/game/versions)
  [[ "$code" == 200 ]] || {
    echo "CurseForge game versions returned ${code}" >&2
    cat "$work/versions.json" >&2
    exit 1
  }
  code=$(http_code "$work/types.json" \
    -H "X-Api-Token: ${CURSEFORGE_TOKEN}" \
    https://minecraft.curseforge.com/api/game/version-types)
  [[ "$code" == 200 ]] || {
    echo "CurseForge game version types returned ${code}" >&2
    cat "$work/types.json" >&2
    exit 1
  }

  # Resolve every target before the first upload, so a catalog error cannot
  # leave a release published only on Modrinth.
  resolve_catalog "$work/versions.json" "$work/types.json"

  code=$(http_code "$work/files.json" \
    -H "X-Api-Token: ${CURSEFORGE_TOKEN}" \
    "https://minecraft.curseforge.com/api/projects/${CURSEFORGE_PROJECT_ID}/files")
  if [[ "$code" == 200 ]]; then
    files_listed=yes
  else
    files_listed=no
    echo "CurseForge file list returned ${code}. A repeated run may upload the same jar again." >&2
  fi

  for i in "${!targets[@]}"; do
    read -r loader game java suffix <<< "${targets[i]}"
    modrinth_upload "${version}+${suffix}" "Villager Market ${version} for ${loader} ${game}" "${loader,,}" "$game" "${jar_paths[i]}"
  done
  for i in "${!targets[@]}"; do
    read -r loader game java suffix <<< "${targets[i]}"
    curseforge_upload "Villager Market ${version} for ${loader} ${game}" "$loader" "${jar_paths[i]}" "${catalog_ids[i]}"
  done
  github_release "$TAG" "${jar_paths[@]}"
}

[[ $# -ge 1 ]] || die "Usage: release-publish.sh check-env|check-catalog|classify|upload ..."
cmd=$1
shift
case "$cmd" in
  check-env) check_env ;;
  check-catalog)
    [[ $# -eq 2 ]] || die "Usage: release-publish.sh check-catalog <versions.json> <types.json>"
    resolve_catalog "$1" "$2"
    ;;
  classify)
    [[ $# -eq 2 ]] || die "Usage: release-publish.sh classify <jars-dir> <version>"
    classify "$1" "$2"
    printf '%s\n' "${jar_paths[@]}"
    ;;
  upload)
    [[ $# -eq 3 ]] || die "Usage: release-publish.sh upload <version> <changelog> <jars-dir>"
    upload "$1" "$2" "$3"
    ;;
  *) die "Unknown command: ${cmd}" ;;
esac
