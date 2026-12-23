# Base image of the release build (see mvn_docker_image.yaml): Java plus the GDAL tools the app calls.
FROM eclipse-temurin:21-jdk-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends gdal-bin python3-gdal \
    && rm -rf /var/lib/apt/lists/*
