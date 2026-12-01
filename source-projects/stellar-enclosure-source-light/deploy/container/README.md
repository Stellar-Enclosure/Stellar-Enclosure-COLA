# OCI image delivery

The image and workload default to `prod,readwrite,outbox`. Set the existing `LIGHT_SHARDING_MASTER_DATA_REPLICA_URL`, `LIGHT_SHARDING_SHARD_0_REPLICA_URL` and `LIGHT_SHARDING_SHARD_1_REPLICA_URL` for the three corresponding replicas. Before the approved migration startup, provision an empty `egon_outbox` schema on each primary and follow the Transactional Outbox instructions in the generated project README. Keep the same topology profile if stopping broker delivery on an already migrated database.

The portable Dockerfile builds the executable from source and runs it as a numeric non-root user. Docker, Podman and nerdctl can build the same image from the repository root.

```bash
docker build --build-arg CONTAINER_ENGINE=docker -f deploy/container/Dockerfile -t application:local .
podman build --build-arg CONTAINER_ENGINE=podman -f deploy/container/Dockerfile -t application:local .
nerdctl build --build-arg CONTAINER_ENGINE=nerdctl -f deploy/container/Dockerfile -t application:local .
```

Jenkins can build and publish the image using the selected engine and registry credentials. Deploy its verified digest through the [Kubernetes delivery contract](../kubernetes/README.md). Kubernetes sets runtime inputs, mounts the configuration and Pod credentials, and probes the management listener. The platform provisions persistent data stores and manages public routes.
