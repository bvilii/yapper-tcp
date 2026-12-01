package io.github.bvilii.yapper.common.message;

import io.github.bvilii.yapper.common.message.client.ClientMessage;
import io.github.bvilii.yapper.common.message.client.SendChat;
import io.github.bvilii.yapper.common.message.server.ChatMessage;
import io.github.bvilii.yapper.common.message.server.ServerMessage;
import io.github.bvilii.yapper.common.model.MessageInfo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MessageCodecTest {
    private final MessageCodec codec = new MessageCodec();

    @Test
    void clientMessageSurvivesEncodeAndDecode() throws InvalidMessageException {
        SendChat original = new SendChat(42, "hello");

        ClientMessage decoded = codec.decodeClientMessage(codec.encode(original));

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void serverMessageSurvivesEncodeAndDecode() throws InvalidMessageException {
        ChatMessage original = new ChatMessage(new MessageInfo(1, 42, "bela", "hi", 1_700_000_000_000L));

        ServerMessage decoded = codec.decodeServerMessage(codec.encode(original));

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void decodeReadsAHandWrittenLine() throws InvalidMessageException {
        ClientMessage decoded = codec.decodeClientMessage("{\"type\":\"CHAT\",\"roomId\":7,\"text\":\"hey\"}");

        assertThat(decoded).isEqualTo(new SendChat(7, "hey"));
    }

    @Test
    void decodeRejectsInvalidJson() {
        assertThatThrownBy(() -> codec.decodeClientMessage("not json"))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    void decodeRejectsAnUnknownType() {
        assertThatThrownBy(() -> codec.decodeClientMessage("{\"type\":\"FOO\"}"))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    void decodeRejectsAMessageWithoutAType() {
        assertThatThrownBy(() -> codec.decodeClientMessage("{\"roomId\":7,\"text\":\"hey\"}"))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    void clientDecoderRejectsAServerOnlyType() {
        assertThatThrownBy(() -> codec.decodeClientMessage("{\"type\":\"ERROR\",\"reason\":\"x\"}"))
                .isInstanceOf(InvalidMessageException.class);
    }
}