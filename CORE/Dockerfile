FROM ghcr.io/eivarin/coreemu:coreemu-9.2.1

# Atualizar repositórios e instalar dependências
RUN apt-get update && \
    apt-get install -y \
    openjdk-17-jdk \
    openjdk-17-jre \
    maven \
    python3 \
    wget \
    xz-utils \
    libgtk-3-0 \
    libdbus-glib-1-2 \
    libxt6 \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

RUN wget -O /tmp/firefox.tar.bz2 "https://download.mozilla.org/?product=firefox-latest&os=linux64&lang=en-US" && \
    tar -xJf /tmp/firefox.tar.bz2 -C /opt/ && \
    ln -s /opt/firefox/firefox /usr/local/bin/firefox && \
    rm /tmp/firefox.tar.bz2

# Configurar variáveis de ambiente do Java
ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
ENV PATH="${JAVA_HOME}/bin:${PATH}"

# Verificar instalação
RUN java -version && javac -version

# Manter o restante da configuração do CORE
WORKDIR /root