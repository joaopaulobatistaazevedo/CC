CC      := gcc
CFLAGS  := -Wall -O2 -Iinclude

SRC_DIR := src
OBJ_DIR := build
BIN_DIR := bin

# -------------------- Cores --------------------
GREEN  := \033[0;32m
BLUE   := \033[0;34m
YELLOW := \033[1;33m
RED    := \033[0;31m
CYAN   := \033[0;36m
RESET  := \033[0m

# -------------------- Detectar todos os ficheiros .c --------------------
SOURCES := $(wildcard $(SRC_DIR)/*.c)
OBJECTS := $(patsubst $(SRC_DIR)/%.c,$(OBJ_DIR)/%.o,$(SOURCES))
TARGETS := $(BIN_DIR)/server $(BIN_DIR)/client

# -------------------- Alvo principal --------------------
all: $(TARGETS)
	@echo "$(GREEN)✔ Build concluído! Executáveis em $(BIN_DIR)/$(RESET)"

# -------------------- Executáveis --------------------
$(BIN_DIR)/server: $(OBJ_DIR)/nave_mae.o
	@mkdir -p $(BIN_DIR)
	@echo "$(BLUE)=== Compilando Servidor ===$(RESET)"
	@$(CC) $(CFLAGS) -o $@ $^
	@echo "$(GREEN)Servidor pronto: $@$(RESET)\n"

$(BIN_DIR)/client: $(OBJ_DIR)/rover.o
	@mkdir -p $(BIN_DIR)
	@echo "$(BLUE)=== Compilando Cliente ===$(RESET)"
	@$(CC) $(CFLAGS) -o $@ $^
	@echo "$(GREEN)Cliente pronto: $@$(RESET)\n"

# -------------------- Objetos --------------------
$(OBJ_DIR)/%.o: $(SRC_DIR)/%.c
	@mkdir -p $(OBJ_DIR)
	@echo "$(YELLOW)Compilando objeto: $(CYAN)$<$(RESET)"
	@$(CC) $(CFLAGS) -c $< -o $@

# -------------------- Limpeza --------------------
clean:
	@echo "$(RED)=== Limpando build/ e bin/ ===$(RESET)"
	@rm -rf $(OBJ_DIR) $(BIN_DIR)
	@echo "$(RED)✔ Limpeza concluída!$(RESET)"

# -------------------- Phony --------------------
.PHONY: all clean
