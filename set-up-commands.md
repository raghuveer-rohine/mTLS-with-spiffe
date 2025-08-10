Step - 1
cd ~/spiffe-poc

# Create directory to persist SPIRE server data
mkdir -p spire-data

# (Optional) Create agent socket dir – used for communication between server and agent
mkdir -p tmp/spire-agent

step - create server.conf - vi server.conf

server {
bind_address = "0.0.0.0"
bind_port = 8081
data_dir = "/spire/data"
trust_domain = "example.org"
}

plugins {
DataStore "sql" {
plugin_data {
database_type = "sqlite3"
connection_string = "/spire/data/datastore.sqlite3"
}
}

NodeAttestor "join_token" {
plugin_data {}
}

KeyManager "memory" {
plugin_data {}
}
}

Step - 2 - run the spire server
docker run -d \
--name spire-server \
--network spire-network \
-p 8081:8081 \
-v $(pwd)/server.conf:/opt/spire/conf/server/server.conf \
-v $(pwd)/spire-data:/spire/data \
-v $(pwd)/tmp/spire-agent:/run/spire \
ghcr.io/spiffe/spire-server:1.8.5 \
spire-server run -config /opt/spire/conf/server/server.conf


Step 3 - Create token -

docker exec spire-server /opt/spire/bin/spire-server token generate -spiffeID spiffe://example.org/server_agent -ttl 86400

docker exec spire-server /opt/spire/bin/spire-server token generate -spiffeID spiffe://example.org/client_agent -ttl 86400

Step -4 - create agent config file
vi server-agent.conf

agent {
data_dir = "/spire/data"
log_level = "DEBUG"
server_address = "host.docker.internal"
server_port = "8081"
socket_path = "/run/spire/agent.sock"
trust_bundle_path = "/opt/spire/conf/agent/bundle.crt"
trust_domain = "example.org"
join_token = "c5f65cab-4c01-4c61-9980-90856efc78ec" # token for spiffe://example.org/server_agent
}

plugins {
NodeAttestor "join_token" {
plugin_data {}
}

    KeyManager "memory" {
      plugin_data {}
    }

    WorkloadAttestor "unix" {
      plugin_data {}
    }
}

vi client-agent.conf -
agent {
data_dir = "/spire/data"
log_level = "DEBUG"
server_address = "host.docker.internal"
server_port = "8081"
socket_path = "/run/spire/agent.sock"
trust_bundle_path = "/opt/spire/conf/agent/bundle.crt"
trust_domain = "example.org"
join_token = "ee071447-39fe-45f1-8c9c-9014cc9363ef" # token for spiffe://example.org/client_agent
}

plugins {
NodeAttestor "join_token" {
plugin_data {}
}

    KeyManager "memory" {
      plugin_data {}
    }

    WorkloadAttestor "unix" {
      plugin_data {}
    }
}


Step 5 - Update the token in the above agent.conf

Step 6 - Create a bundle.crt -

docker exec spire-server /opt/spire/bin/spire-server bundle show -format pem > bundle.crt

Step 7 - run the agent docker container-for server -

docker run -d \
--name spire-agent-server \
--network spire-network \
--pid=host \
-v $(pwd)/server-agent.conf:/opt/spire/conf/agent/agent.conf \
-v $(pwd)/bundle.crt:/opt/spire/conf/agent/bundle.crt \
-v $(pwd)/spire-data-server:/spire/data \
-v $(pwd)/tmp/spire-agent-server:/run/spire \
-v $(pwd)/svids-server:/svids \
ghcr.io/spiffe/spire-agent:1.8.5 \
spire-agent run -config /opt/spire/conf/agent/agent.conf

for client -

docker run -d \
--name spire-agent-client \
--network spire-network \
--pid=host \
-v $(pwd)/client-agent.conf:/opt/spire/conf/agent/agent.conf \
-v $(pwd)/bundle.crt:/opt/spire/conf/agent/bundle.crt \
-v $(pwd)/spire-data-client:/spire/data \
-v $(pwd)/tmp/spire-agent-client:/run/spire \
-v $(pwd)/svids-client:/svids \
ghcr.io/spiffe/spire-agent:1.8.5 \
spire-agent run -config /opt/spire/conf/agent/agent.conf


step 7 - First, let's manually create the workload entry with the correct SPIFFE ID

docker exec spire-server /opt/spire/bin/spire-server entry create \
-spiffeID spiffe://example.org/java-server \
-parentID "spiffe://example.org/spire/agent/join_token/b0548791-9e70-40d6-9fb7-6d5916d77a29" \
-selector unix:uid:0 \
-ttl 3600

docker exec spire-server /opt/spire/bin/spire-server entry create \
-spiffeID spiffe://example.org/java-client \
-parentID "spiffe://example.org/spire/agent/join_token/8a6f87f2-a9d4-46e2-a011-0e51ebe56ebe" \
-selector unix:uid:0 \
-ttl 3600

step 8 -  Verify the entry was created
docker exec spire-server /opt/spire/bin/spire-server entry show

step 9 -  Test that the agent can now fetch the SVID
docker exec spire-agent-client /opt/spire/bin/spire-agent api fetch x509 -socketPath /run/spire/agent.sock

docker exec spire-agent-server /opt/spire/bin/spire-agent api fetch x509 -socketPath /run/spire/agent.sock

step 10 - create java-spiffe-helper.properties
cat > java-spiffe-helper-server.properties << 'EOF'
keyStorePath=/svids-server/keystore.p12
keyStorePass=server123
keyPass=server123
trustStorePath=/svids-server/truststore.p12
trustStorePass=trust123
keyStoreType=pkcs12

# Path to the Workload API socket for the server agent
spiffeSocketPath=unix:///run/spire/agent.sock

EOF

cat > java-spiffe-helper-client.properties << 'EOF'
keyStorePath=/svids-client/keystore.p12
keyStorePass=client123
keyPass=client123
trustStorePath=/svids-client/truststore.p12
trustStorePass=trust123
keyStoreType=pkcs12

# Path to the Workload API socket for the server agent
spiffeSocketPath=unix:///run/spire/agent.sock

EOF

step 11- Here in this step make sure the dir name is same for docker container and host.

docker run -d \
--user root \
-v $(pwd)/java-spiffe-helper-server.properties:/opt/spiffe/java-spiffe-helper/conf/helper.properties \
-v $(pwd)/tmp/spire-agent-server:/run/spire/ \
-v $(pwd)/svids-server:/svids-server \
ghcr.io/spiffe/java-spiffe-helper:0.8.13 \
-config /opt/spiffe/java-spiffe-helper/conf/helper.properties

docker run -d \
--user root \
--network spire-network \
-v $(pwd)/java-spiffe-helper-client.properties:/opt/spiffe/java-spiffe-helper/conf/helper.properties \
-v $(pwd)/tmp/spire-agent-client:/run/spire \
-v $(pwd)/svids-client:/svids-client \
ghcr.io/spiffe/java-spiffe-helper:0.8.13 \
-config /opt/spiffe/java-spiffe-helper/conf/helper.properties

