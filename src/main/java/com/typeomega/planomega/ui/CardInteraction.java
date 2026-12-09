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

    @Nullable
    private UUID wireSrcNodeId;
    private int wireSrcPortIdx = -1;
    @Nullable
    private PortHover hoveredPort;

    public boolean isWiring() {
        return wireSrcNodeId != null;
    }

    public void clearWire() {
        wireSrcNodeId = null;
        wireSrcPortIdx = -1;
    }

    @Nullable
    public PortHover hoveredPort() {
        return hoveredPort;
    }

    public void updatePortHover(final BoardSession session, final float wx, final float wy) {
        hoveredPort = null;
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
                hoveredPort = new PortHover(n.id, row, true, cm.outputs.get(row));
                return;
            }
            if (lx >= CardLayout.IN_RAIL_X && lx < CardLayout.IN_RAIL_X + CardLayout.RAIL_W && row < cm.inputs.size()) {
                hoveredPort = new PortHover(n.id, row, false, cm.inputs.get(row));
                return;
            }
        }
    }

    public void drawPendingWire(final BoardSession session, final float worldMouseX, final float worldMouseY) {
        if (wireSrcNodeId == null || wireSrcPortIdx < 0) return;
        final Node src = session.graph().nodes.get(wireSrcNodeId);
        final CardLayout cl = session.cardLayout(wireSrcNodeId);
        if (src == null || cl == null) {
            clearWire();
            return;
        }
        final float x0 = src.x + CardLayout.W;
        final float y0 = src.y + cl.outputAnchorY(wireSrcPortIdx);
        final float dx = worldMouseX - x0;
        final float dy = worldMouseY - y0;
        final float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;
        final float nx = -dy / len * 1.25f;
        final float ny = dx / len * 1.25f;
        Hyb.beginBatch();
        Hyb.triangle(x0 + nx, y0 + ny, x0 - nx, y0 - ny, worldMouseX + nx, worldMouseY + ny, Hyb.GOLD);
        Hyb.triangle(x0 - nx, y0 - ny, worldMouseX - nx, worldMouseY - ny, worldMouseX + nx, worldMouseY + ny, Hyb.GOLD);
        Hyb.endBatch();
    }

    public boolean handleHeaderClick(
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
            return true;
        }
        if (lx >= 24 && lx < 40) {
            machineDropdown.open(n.id);
            return true;
        }

        final CardModel cm = session.cardModel(n.id);
        float right = CardLayout.W - CardLayout.PAD;
        if (cm != null && cm.gregtech) {
            final Hyb.Tier t = Hyb.tier(cm.tier);
            final float tierW = Hyb.width(t.name()) + 10;
            final float tierX = right - tierW;
            if (lx >= tierX && lx < right) {
                session.stepTier(n.id, button == 1 ? -1 : 1);
                return true;
            }
            right = tierX - 3;

            final float ampW = Hyb.width(cm.amps + "A") + 8;
            final float ampX = right - ampW;
            if (lx >= ampX && lx < right) {
                session.stepAmps(n.id, button == 1 ? -1 : 1);
                return true;
            }
            right = ampX - 4;
        }
        if (lx >= 44 && lx < right) {
            machineDropdown.open(n.id);
            return true;
        }
        return false;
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
            final int button) {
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

        if (isOutput) {
            if (button == 1) {
                session.disconnectPort(n.id, row, true);
                clearWire();
            } else if (button == 0) {
                wireSrcNodeId = n.id;
                wireSrcPortIdx = row;
            }
            return true;
        }

        if (button == 1) {
            session.disconnectPort(n.id, row, false);
            clearWire();
            return true;
        }
        if (button == 0 && wireSrcNodeId != null && wireSrcPortIdx >= 0) {
            session.connectPorts(wireSrcNodeId, wireSrcPortIdx, n.id, row);
            clearWire();
            return true;
        }
        return false;
    }

    public boolean handleWheel(final BoardSession session, final float wx, final float wy, final double delta) {
        for (final Node n : session.graph().getNodes()) {
            final CardLayout cl = session.cardLayout(n.id);
            if (cl == null) continue;
            final float lx = wx - n.x;
            final float ly = wy - n.y;
            if (lx >= CardLayout.WELL_X
                    && lx < CardLayout.WELL_X + CardLayout.WELL_W
                    && ly >= CardLayout.RAILS_Y
                    && ly < CardLayout.RAILS_Y + cl.railsH) {
                session.stepMachineCount(n.id, delta > 0 ? 1 : -1);
                return true;
            }
        }
        return false;
    }
}
