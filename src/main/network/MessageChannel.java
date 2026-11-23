package main.network;

import main.network.protocol.Message;

public interface MessageChannel{
    boolean send(Message message);
    void close();
}
