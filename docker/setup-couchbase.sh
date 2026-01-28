#!/bin/bash
set -e

COUCHBASE_HOST="couchbase-server"
ADMIN_USER="Administrator"
ADMIN_PASS="password"
BUCKET_NAME="syncrepo"
SYNC_GATEWAY_USER="sync_gateway"
SYNC_GATEWAY_PASS="sync_gateway_pass"

echo "Waiting for Couchbase Server to be ready..."
until curl -s http://${COUCHBASE_HOST}:8091/pools > /dev/null; do
    sleep 2
done

echo "Initializing Couchbase cluster..."
/opt/couchbase/bin/couchbase-cli cluster-init \
    -c ${COUCHBASE_HOST}:8091 \
    --cluster-username ${ADMIN_USER} \
    --cluster-password ${ADMIN_PASS} \
    --cluster-ramsize 512 \
    --cluster-index-ramsize 256 \
    --services data,index,query

echo "Creating bucket '${BUCKET_NAME}'..."
/opt/couchbase/bin/couchbase-cli bucket-create \
    -c ${COUCHBASE_HOST}:8091 \
    -u ${ADMIN_USER} \
    -p ${ADMIN_PASS} \
    --bucket ${BUCKET_NAME} \
    --bucket-type couchbase \
    --bucket-ramsize 256 \
    --enable-flush 1

echo "Waiting for bucket to be ready..."
sleep 5

echo "Creating Sync Gateway user..."
/opt/couchbase/bin/couchbase-cli user-manage \
    -c ${COUCHBASE_HOST}:8091 \
    -u ${ADMIN_USER} \
    -p ${ADMIN_PASS} \
    --set \
    --rbac-username ${SYNC_GATEWAY_USER} \
    --rbac-password ${SYNC_GATEWAY_PASS} \
    --roles mobile_sync_gateway[${BUCKET_NAME}] \
    --auth-domain local

echo "Couchbase Server setup complete!"
