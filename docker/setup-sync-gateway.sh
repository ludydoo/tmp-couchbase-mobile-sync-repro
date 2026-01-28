#!/bin/bash
set -e

SG_ADMIN_URL="http://sync-gateway:4985"

echo "Waiting for Sync Gateway to be ready..."
until curl -s ${SG_ADMIN_URL}/ > /dev/null 2>&1; do
    echo "Sync Gateway not ready yet, waiting..."
    sleep 3
done

echo "Sync Gateway is up. Creating database 'syncrepo'..."

# Create the database via Admin API
# Wait a bit more for query service to be fully ready
echo "Waiting for query service..."
sleep 10

curl -X PUT "${SG_ADMIN_URL}/syncrepo/" \
  -H "Content-Type: application/json" \
  -d '{
    "bucket": "syncrepo",
    "num_index_replicas": 0,
    "enable_shared_bucket_access": true,
    "import_docs": true,
    "guest": {
      "disabled": false,
      "admin_channels": ["*"]
    }
  }'

echo ""
echo "Database 'syncrepo' created successfully!"

# Verify the database
echo "Verifying database..."
curl -s "${SG_ADMIN_URL}/syncrepo/" | head -100

echo ""
echo "Sync Gateway setup complete!"
