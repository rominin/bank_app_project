#!/bin/bash
set -euo pipefail

/opt/bitnami/kafka/bin/kafka-topics.sh \
  --bootstrap-server kafka:29092 \
  --create \
  --if-not-exists \
  --topic bank-logs \
  --partitions 3 \
  --replication-factor 1

/opt/bitnami/kafka/bin/kafka-topics.sh \
  --bootstrap-server kafka:29092 \
  --list