CC = gcc
CFLAGS = -Wall -O2 -Icommon   # inclui os headers da pasta common

all: server client

# ===================== Servidor =====================
server: nave_mae/mission_server.o
	$(CC) $(CFLAGS) -o $@ $^

nave_mae/mission_server.o: nave_mae/mission_server.c common/message_format.h
	$(CC) $(CFLAGS) -c nave_mae/mission_server.c -o nave_mae/mission_server.o

# ===================== Cliente =====================
client: rover/mission_client.o
	$(CC) $(CFLAGS) -o $@ $^

rover/mission_client.o: rover/mission_client.c common/message_format.h
	$(CC) $(CFLAGS) -c rover/mission_client.c -o rover/mission_client.o

# ===================== Limpeza =====================
clean:
	rm -f nave_mae/*.o rover/*.o server client

.PHONY: all clean
