package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.GraphActions;
import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Manages inline numeric editing for card machine counts and port target rates.
 */
public final class CardInlineEditor {

    public enum Kind {
        MACHINE_COUNT,
        PORT_RATE
    }

    @Nullable
    private Kind kind;
    @Nullable
    private UUID nodeId;
    private int portIndex = -1;
    private boolean portOutput;
    private String buffer = "";

    public boolean isEditing() {
        return kind != null && nodeId != null;
    }

    public boolean isEditingCount(final UUID id) {
        return kind == Kind.MACHINE_COUNT && id.equals(nodeId);
    }

    public boolean isEditingPort(final UUID id, final int idx, final boolean output) {
        return kind == Kind.PORT_RATE && id.equals(nodeId) && portIndex == idx && portOutput == output;
    }

    public String buffer() {
        return buffer;
    }

    public void beginCount(final UUID nodeId, final String initial) {
        this.kind = Kind.MACHINE_COUNT;
        this.nodeId = nodeId;
        this.portIndex = -1;
        this.buffer = initial != null ? initial : "";
    }

    public void beginPort(final UUID nodeId, final int portIndex, final boolean output, final String initial) {
        this.kind = Kind.PORT_RATE;
        this.nodeId = nodeId;
        this.portIndex = portIndex;
        this.portOutput = output;
        this.buffer = initial != null ? initial : "";
    }

    public void cancel() {
        this.kind = null;
        this.nodeId = null;
        this.portIndex = -1;
        this.buffer = "";
    }

    public void commit(final BoardSession session) {
        if (!isEditing()) return;
        final Node n = session.graph().nodes.get(nodeId);
        if (n == null) {
            cancel();
            return;
        }
        final double val = GraphActions.parsePositiveDouble(buffer);
        if (kind == Kind.MACHINE_COUNT) {
            if (val > 0) {
                final PinRule cur = PinRule.of(n);
                final PinRule rule = cur == PinRule.ANY ? PinRule.UP_TO : cur;
                session.setMachineCount(n.id, rule, val);
            }
        } else if (kind == Kind.PORT_RATE) {
            final double perSec = val > 0 ? val / Math.max(1e-6, session.rateUnit().perSecond) : 0.0;
            session.setPortTargetRate(n.id, portIndex, portOutput, perSec);
        }
        cancel();
    }

    public boolean keyPressed(final BoardSession session, final int keyCode) {
        if (!isEditing()) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!buffer.isEmpty()) buffer = buffer.substring(0, buffer.length() - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            commit(session);
            return true;
        }
        return true;
    }

    public boolean charTyped(final char ch) {
        if (!isEditing()) return false;
        if ((ch >= '0' && ch <= '9') || ch == '.' || ch == ',') {
            if (buffer.length() < 12) buffer += ch;
        }
        return true;
    }
}
