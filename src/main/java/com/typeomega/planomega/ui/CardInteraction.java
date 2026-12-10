package com.typeomega.planomega.ui;

import com.typeomega.planomega.data.flowchart.Node;
import com.typeomega.planomega.data.flowchart.PinRule;
import com.typeomega.planomega.ui.card.CardFace;
import com.typeomega.planomega.ui.card.CardLayout;
import com.typeomega.planomega.ui.card.CardModel;
import com.typeomega.planomega.ui.theme.Hyb;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * Handles card header button hits, center count/rule edits, port inline [~]/[Set] controls,
 * port hover tracking, and interactive port-to-port wiring.
 */
public final class CardInteraction {

    public record PortHover(UUID nodeId, int portIndex, boolean output, CardModel.PortView view) {}

    public enum HeaderHit { NONE, HANDLED, TITLE_PRESSED }

    @FunctionalInterface
    public interface PortClickCallback {
        void onClick(String key, boolean output, UUID nodeId, int portIndex);
    }

    private record PortPress(UUID nodeId, int portIndex, boolean output, String key, double pressX, double pressY, int color) {}

    @Nullable
    private PortPress pendingPortPress;
    private boolean wireDragging;
    @Nullable
    private PortHover hoveredPort;

    public boolean isWiring() {
        return pendingPortPress != null && wireDragging;
    }

    public boolean hasPendingPortPress() {
        return pendingPortPress != null;
    }

    public void clearWire() {
        pendingPortPress = null;
        wireDragging = false;
    }

    public void updatePortDrag(final double mx, final double my) {
        if (pendingPortPress != null && !wireDragging) {
            if (Math.hypot(mx - pendingPortPress.pressX(), my - pendingPortPress.pressY()) >= 5.0) {
                wireDragging = true;
            }
        }
    }

    @Nullable
    public PortHover hoveredPort() {
        return hoveredPort;
    }

    public void updatePortHover(final BoardSession session, final float wx, final float wy) {
        hoveredPort = findPortAt(session, wx, wy);
    }

    @Nullable
    private static PortHover findPortAt(final BoardSession session, final float wx, final float wy) {
        for (final Node n : session.graph().getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            final CardModel cm = session.cardModel(n.id);
            if (cl == null || cm == null) continue;
            final float lx = wx - n.x;
            final float ly = wy - n.y;
            if (lx < 0 || lx >= CardLayout.W || ly < CardLayout.RAILS_Y || ly >= CardLayout.RAILS_Y + cl.railsH) {
                continue;
            }
            final int row = (int) ((ly - CardLayout.RAILS_Y) / CardLayout.ROW);
            if (row < 0) continue;
            if (lx >= CardLayout.OUT_RAIL_X && lx < CardLayout.OUT_RAIL_X + CardLayout.RAIL_W && row < cm.outputs.size()) {
                return new PortHover(n.id, row, true, cm.outputs.get(row));
            }
            if (lx >= CardLayout.IN_RAIL_X && lx < CardLayout.IN_RAIL_X + CardLayout.RAIL_W && row < cm.inputs.size()) {
                return new PortHover(n.id, row, false, cm.inputs.get(row));
            }
        }
        return null;
    }

    public void drawPendingWire(final BoardSession session, final float worldMouseX, final float worldMouseY) {
        if (!wireDragging || pendingPortPress == null) return;
        final Node src = session.graph().nodes.get(pendingPortPress.nodeId());
        final CardLayout cl = session.cardLayout(pendingPortPress.nodeId());
        if (src == null || cl == null) {
            clearWire();
            return;
        }
        final float x0 = src.x + (pendingPortPress.output() ? CardLayout.W : 0);
        final float y0 = src.y + (pendingPortPress.output()
                ? cl.outputAnchorY(pendingPortPress.portIndex())
                : cl.inputAnchorY(pendingPortPress.portIndex()));
        final float dx = worldMouseX - x0;
        final float dy = worldMouseY - y0;
        final float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;
        final float nx = -dy / len * 1.6f;
        final float ny = dx / len * 1.6f;
        Hyb.beginBatch();
        Hyb.triangle(x0 + nx, y0 + ny, x0 - nx, y0 - ny, worldMouseX + nx, worldMouseY + ny, pendingPortPress.color());
        Hyb.triangle(x0 - nx, y0 - ny, worldMouseX - nx, worldMouseY - ny, worldMouseX + nx, worldMouseY + ny, pendingPortPress.color());
        Hyb.endBatch();
    }

    public HeaderHit handleHeaderClick(
            final BoardSession session,
            final MachineDropdown machineDropdown,
            final CardActionMenu actionMenu,
            final Node n,
            final float lx,
            final int screenX,
            final int screenY,
            final int button) {
        if (lx >= 6 && lx < 22) {
            actionMenu.open(n.id, screenX, screenY);
            return HeaderHit.HANDLED;
        }
        if (lx >= 24 && lx < 40) {
            machineDropdown.open(n.id);
            return HeaderHit.HANDLED;
        }

        final CardModel cm = session.cardModel(n.id);
        float right = CardLayout.W - CardLayout.PAD;
        if (cm != null && cm.gregtech) {
            final Hyb.Tier t = Hyb.tier(cm.tier);
            final float tierW = Hyb.width(t.name()) + 10;
            final float tierX = right - tierW;
            if (lx >= tierX && lx < right) {
                session.stepTier(n.id, button == 1 ? -1 : 1);
                return HeaderHit.HANDLED;
            }
            right = tierX - 3;

            final float ampW = Hyb.width(cm.amps + "A") + 8;
            final float ampX = right - ampW;
            if (lx >= ampX && lx < right) {
                session.stepAmps(n.id, button == 1 ? -1 : 1);
                return HeaderHit.HANDLED;
            }
            right = ampX - 4;
        }
        if (lx >= 44 && lx < right) {
            return HeaderHit.TITLE_PRESSED;
        }
        return HeaderHit.NONE;
    }

    public boolean handleWellClick(
            final BoardSession session,
            final CardInlineEditor editor,
            final Node n,
            final float lx,
            final float ly,
            final int button) {
        if (lx < CardLayout.WELL_X || lx >= CardLayout.WELL_X + CardLayout.WELL_W) return false;
        final float ctrlY = CardLayout.RAILS_Y + CardLayout.PICTURE + CardLayout.COUNT_GAP + 12;
        if (ly < ctrlY || ly >= ctrlY + 14) return false;

        final PinRule rule = PinRule.of(n);
        if (rule == PinRule.ANY) {
            if (button == 1) session.cyclePinRule(n.id);
            else editor.beginCount(n.id, "1");
            return true;
        }
        final float midX = CardLayout.WELL_X + CardLayout.WELL_W / 2f;
        if (lx < midX) {
            session.cyclePinRule(n.id);
        } else {
            editor.beginCount(n.id, CardFace.setText(n.machineConfig.getMachineCount()));
        }
        return true;
    }

    public boolean handlePortClick(
            final BoardSession session,
            final CardInlineEditor editor,
            final Node n,
            final float lx,
            final float ly,
            final int button,
            final double screenX,
            final double screenY) {
        if (ly < CardLayout.RAILS_Y) return false;
        final int row = (int) ((ly - CardLayout.RAILS_Y) / CardLayout.ROW);
        if (row < 0) return false;

        final boolean onOut = lx >= CardLayout.OUT_RAIL_X && lx < CardLayout.OUT_RAIL_X + CardLayout.RAIL_W;
        final boolean onIn = lx >= CardLayout.IN_RAIL_X && lx < CardLayout.IN_RAIL_X + CardLayout.RAIL_W;
        if (!onOut && !onIn) return false;

        final CardModel cm = session.cardModel(n.id);
        final boolean isOutput = onOut;
        final int count = isOutput ? n.outputs.size() : n.inputs.size();
        if (row >= count) return false;

        final CardModel.PortView pv = cm != null
                ? (isOutput ? cm.outputs.get(row) : cm.inputs.get(row))
                : null;

        // Check inline [~] and [Set] controls at bottom of unwired port rows
        if (button == 0 && pv != null && !pv.wired()) {
            final float rowTop = CardLayout.RAILS_Y + row * CardLayout.ROW;
            final float cy = rowTop + CardLayout.ROW - CardLayout.CTRL_H - 3;
            final float tx = isOutput ? CardLayout.OUT_RAIL_X + 4 : CardLayout.IN_RAIL_X + CardLayout.TEXT_X;
            if (ly >= cy && ly < cy + CardLayout.CTRL_H) {
                if (lx >= tx && lx < tx + CardLayout.CTRL_KEY) {
                    session.togglePortTarget(n.id, row, isOutput, pv.perSecond());
                    return true;
                }
                final float sbx = tx + CardLayout.CTRL_KEY + CardLayout.CTRL_GAP;
                if (lx >= sbx && lx < sbx + CardLayout.CTRL_BOX) {
                    final String init = pv.targetRate() > 0
                            ? CardFace.setText(pv.targetRate() * session.rateUnit().perSecond)
                            : "";
                    editor.beginPort(n.id, row, isOutput, init);
                    return true;
                }
            }
        }

        if (button == 1) {
            session.disconnectPort(n.id, row, isOutput);
            clearWire();
            return true;
        }
        if (button == 0 && pv != null) {
            final var portList = isOutput ? n.outputs : n.inputs;
            final int col = row < portList.size() ? portList.get(row).getArrowColor() : Hyb.GOLD;
            pendingPortPress = new PortPress(n.id, row, isOutput, pv.key(), screenX, screenY, col);
            wireDragging = false;
            return true;
        }
        return false;
    }

    public boolean finishPortGesture(
            final BoardSession session,
            final float wx,
            final float wy,
            final PortClickCallback onClickPort) {
        if (pendingPortPress == null) return false;
        final PortPress p = pendingPortPress;
        final boolean dragged = wireDragging;
        clearWire();
        if (dragged) {
            final PortHover target = findPortAt(session, wx, wy);
            if (target != null && !target.nodeId().equals(p.nodeId()) && target.output() != p.output()) {
                if (p.output()) session.connectPorts(p.nodeId(), p.portIndex(), target.nodeId(), target.portIndex());
                else session.connectPorts(target.nodeId(), target.portIndex(), p.nodeId(), p.portIndex());
            } else if (p.output()) {
                session.addProductDrawerFromPort(p.nodeId(), p.portIndex(), p.key(), Math.round(wx), Math.round(wy));
            }
        } else {
            onClickPort.onClick(p.key(), p.output(), p.nodeId(), p.portIndex());
        }
        return true;
    }

    public boolean handleWheel(final BoardSession session, final float wx, final float wy, final double delta) {
        if (!PlannerSettings.scrollChangesValues()) return false;
        final int dir = delta > 0 ? 1 : -1;
        for (final Node n : session.graph().getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            if (cl == null) continue;
            final float lx = wx - n.x;
            final float ly = wy - n.y;
            if (lx >= 0 && lx < CardLayout.W && ly >= 0 && ly < CardLayout.HEADER) {
                final CardModel cm = session.cardModel(n.id);
                if (cm != null && cm.gregtech) {
                    float right = CardLayout.W - CardLayout.PAD;
                    final Hyb.Tier t = Hyb.tier(cm.tier);
                    final float tierX = right - (Hyb.width(t.name()) + 10);
                    if (lx >= tierX && lx < right) { session.stepTier(n.id, dir); return true; }
                    right = tierX - 3;
                    final float ampX = right - (Hyb.width(cm.amps + "A") + 8);
                    if (lx >= ampX && lx < right) { session.stepAmps(n.id, dir); return true; }
                }
            }
            if (lx >= CardLayout.WELL_X
                    && lx < CardLayout.WELL_X + CardLayout.WELL_W
                    && ly >= CardLayout.RAILS_Y
                    && ly < CardLayout.RAILS_Y + cl.railsH) {
                session.stepMachineCount(n.id, dir);
                return true;
            }
        }
        return false;
    }
}
