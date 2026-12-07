#!/usr/bin/env bash
# Coleta as métricas de código usadas na tabela "antes vs. depois" do RELATORIO.md.
#
# Uso:  ./scripts/metricas.sh <diretorio-de-saida>
#   ex.: ./scripts/metricas.sh docs/metricas/antes
#
# Ferramentas:
#   - lizard (NLOC, complexidade ciclomática, nº de parâmetros por método)
#   - PMD 7  (complexidade cognitiva, NPath, violações de boas práticas/design/erros)
set -euo pipefail

OUT="${1:?informe o diretório de saída}"
PMD_VERSION="7.9.0"
PMD_HOME="${PMD_HOME:-/tmp/pmd-bin-${PMD_VERSION}}"
SRC="src/main/java"

mkdir -p "$OUT"

# --- lizard ---------------------------------------------------------------
if ! command -v lizard >/dev/null 2>&1; then
  pip install --quiet --user lizard
  export PATH="$HOME/.local/bin:$PATH"
fi
lizard "$SRC" > "$OUT/lizard.txt" || true

# --- PMD ------------------------------------------------------------------
if [ ! -x "$PMD_HOME/bin/pmd" ]; then
  curl -sSL -o /tmp/pmd.zip \
    "https://github.com/pmd/pmd/releases/download/pmd_releases%2F${PMD_VERSION}/pmd-dist-${PMD_VERSION}-bin.zip"
  unzip -q -o /tmp/pmd.zip -d /tmp
fi

RULES="category/java/bestpractices.xml,category/java/design.xml,category/java/errorprone.xml"
"$PMD_HOME/bin/pmd" check -d "$SRC" -R "$RULES" -f text --no-cache --no-progress \
  2>/dev/null | sed "s#$(pwd)/##" > "$OUT/pmd.txt" || true

# --- Contagens auxiliares -------------------------------------------------
{
  echo "Arquivos .java (produção): $(find "$SRC" -name '*.java' | wc -l)"
  echo "Classes/records/interfaces/enums: $(grep -rhoE '\b(class|record|interface|enum) [A-Z][A-Za-z0-9]*' "$SRC" | wc -l)"
  echo "catch (Exception ...): $(grep -rcE 'catch \((final )?Exception ' "$SRC" | awk -F: '{s+=$2} END {print s+0}')"
  echo "Usos de LocalDate.now() sem Clock: $(grep -rE 'LocalDate\.now\(\)' "$SRC" | wc -l)"
  echo "Imports de java.sql/commons-mail fora de infraestrutura: $(grep -rlE '^import (java\.sql|org\.apache\.commons\.mail)' "$SRC" | grep -v '/infrastructure/' | xargs -r grep -hE '^import (java\.sql|org\.apache\.commons\.mail)' | wc -l)"
  echo "Linhas comentadas com código (ex.: '// x.y();'): $(grep -rE '^\s*//.*\);\s*$' "$SRC" | wc -l)"
  echo "Arquivos de teste: $(find src/test/java -name '*Test.java' 2>/dev/null | wc -l)"
  echo "Métodos @Test: $(grep -rh '@Test' src/test/java 2>/dev/null | wc -l)"
  echo "Violações PMD (bestpractices+design+errorprone): $(grep -c '\.java:' "$OUT/pmd.txt" || true)"
} > "$OUT/contagens.txt"

cat "$OUT/lizard.txt" | sed -n '1,/^1* *file/p' | head -40
echo "-----"
cat "$OUT/contagens.txt"
