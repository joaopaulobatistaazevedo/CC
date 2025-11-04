# CC = gcc
# CFLAGS = -Wall -Wextra -g
# LDFLAGS =

# # Ficheiros objeto
# OBJS = mothership_main.o \
#        mothership.o \
#        mothership_handlers.o \
#        mothership_protocol.o \
#        mothership_transport.o \
#        mothership_rover_mgmt.o \
#        mothership_mission_mgmt.o

# # Executável
# TARGET = mothership

# # Regra principal
# all: $(TARGET)

# $(TARGET): $(OBJS)
# 	$(CC) $(CFLAGS) -o $(TARGET) $(OBJS) $(LDFLAGS)

# # Regras de compilação
# mothership_main.o: mothership_main.c mothership.h
# 	$(CC) $(CFLAGS) -c mothership_main.c

# mothership.o: mothership.c mothership.h mothership_transport.h \
#                    mothership_protocol.h mothership_rover_mgmt.h mothership_mission_mgmt.h
# 	$(CC) $(CFLAGS) -c mothership.c

# mothership_handlers.o: mothership_handlers.c mothership.h
# 	$(CC) $(CFLAGS) -c mothership_handlers.c

# mothership_protocol.o: mothership_protocol.c mothership_protocol.h \
#                        mothership_transport.h message_format.h
# 	$(CC) $(CFLAGS) -c mothership_protocol.c

# mothership_transport.o: mothership_transport.c mothership_transport.h message_format.h
# 	$(CC) $(CFLAGS) -c mothership_transport.c

# mothership_rover_mgmt.o: mothership_rover_mgmt.c mothership_rover_mgmt.h message_format.h
# 	$(CC) $(CFLAGS) -c mothership_rover_mgmt.c

# mothership_mission_mgmt.o: mothership_mission_mgmt.c mothership_mission_mgmt.h \
#                            mothership_rover_mgmt.h mothership_protocol.h message_format.h
# 	$(CC) $(CFLAGS) -c mothership_mission_mgmt.c

# # Limpeza
# clean:
# 	rm -f $(OBJS) $(TARGET)

# .PHONY: all clean
