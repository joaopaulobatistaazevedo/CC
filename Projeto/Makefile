CC = gcc
CFLAGS = -Wall -Wextra -g -Iinclude
LDFLAGS = -pthread

# ------------------------------
# Ficheiros da Nave-Mãe
# ------------------------------
MOTHERSHIP_DIR = mothership
MOTHERSHIP_SRCS = \
	$(MOTHERSHIP_DIR)/mothership_main.c \
	$(MOTHERSHIP_DIR)/mothership.c \
	$(MOTHERSHIP_DIR)/mothership_handlers.c \
	$(MOTHERSHIP_DIR)/mothership_protocol.c \
	$(MOTHERSHIP_DIR)/mothership_transport.c \
	$(MOTHERSHIP_DIR)/mothership_rover_mgmt.c \
	$(MOTHERSHIP_DIR)/mothership_mission_mgmt.c

MOTHERSHIP_OBJS = $(MOTHERSHIP_SRCS:.c=.o)
MOTHERSHIP_BIN = mothership/mothership

# ------------------------------
# Ficheiros do Rover
# ------------------------------
ROVER_DIR = rover
ROVER_SRCS = \
	$(ROVER_DIR)/rover_main.c \
	$(ROVER_DIR)/rover.c \
	$(ROVER_DIR)/rover_protocol.c \
	$(ROVER_DIR)/rover_handlers.c \
	$(ROVER_DIR)/rover_transport.c


ROVER_OBJS = $(ROVER_SRCS:.c=.o)
ROVER_BIN = rover/rover

# ------------------------------
# Regras principais
# ------------------------------
all: mothership rover

mothership: $(MOTHERSHIP_OBJS)
	@echo "🔧 [Compilando Nave-Mãe]"
	$(CC) $(CFLAGS) -o $(MOTHERSHIP_BIN) $(MOTHERSHIP_OBJS) $(LDFLAGS)

rover: $(ROVER_OBJS)
	@echo "🤖 [Compilando Rover]"
	$(CC) $(CFLAGS) -o $(ROVER_BIN) $(ROVER_OBJS) $(LDFLAGS)

# ------------------------------
# Regras de limpeza
# ------------------------------
clean:
	rm -f $(MOTHERSHIP_OBJS) $(ROVER_OBJS) \
	      $(MOTHERSHIP_BIN) $(ROVER_BIN)
	@echo "🧹 Limpeza concluída!"

# ------------------------------
# Regras genéricas de compilação
# ------------------------------
%.o: %.c
	$(CC) $(CFLAGS) -c $< -o $@

.PHONY: all mothership rover clean
