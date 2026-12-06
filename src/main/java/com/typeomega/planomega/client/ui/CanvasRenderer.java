package com.typeomega.planomega.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.typeomega.planomega.audit.AuditReport;
import com.typeomega.planomega.audit.FrictionFlag;
import com.typeomega.planomega.client.ui.CanvasGeometry.EdgeEndpoints;
import com.typeomega.planomega.client.ui.CanvasGeometry.PortHit;
import com.typeomega.planomega.client.ui.CanvasGeometry.Vec2;
import com.typeomega.planomega.model.GroupNode;
import com.typeomega.planomega.model.PlanEdge;
import com.typeomega.planomega.model.PlanGraph;
import com.typeomega.planomega.model.PlanNode;
import com.typeomega.planomega.model.ProcessNode;
import com.typeomega.planomega.model.RecipeNode;
import com.typeomega.planomega.model.ResourceKind;
import com.typeomega.planomega.model.ResourcePort;
import com.typeomega.planomega.model.StickyNoteNode;
import com.typeomega.planomega.model.VirtualRecipeNode;
import com.typeomega.planomega.model.VoltageTier;
import com.typeomega.planomega.solver.SolveResult;
import com.typeomega.planomega.solver.SolveResult.NodeSolveStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Renders the infinite 2D grid, collapsible groups, Bézier resource edges,
 * recipe/virtual/sticky-note cards, ports, and marquee selection box.
 */
public final class CanvasRenderer {

    private static final DecimalFormat AMOUNT_FMT = new DecimalFormat("#.##");

    private CanvasRenderer() {
    }

    public record RenderContext(
            PlanGraph graph,
            CanvasViewport viewport,
            Set<String> selectedNodeIds,
            @Nullable String selectedEdgeId,
            @Nullable String hoveredNodeId,
            @Nullable String hoveredEdgeId,
            @Nullable PortHit hoveredPort,
            @Nullable PortHit wiringSourcePort,
            double mouseWorldX,
            double mouseWorldY,
            boolean showGrid,
            boolean orthogonalRouting,
            @Nullable double[] marqueeWorldBounds,
            @Nullable SolveResult solveResult,
            @Nullable AuditReport auditReport,
            Set<String> searchMatchedNodeIds,
            @Nullable String activeSearchNodeId,
            RateFormatter.RateUnit rateUnit,
            boolean showEut,
            Set<String> collapsedDrawerIds,
            Map<String, DrawerCardRenderer.RateMode> drawerRateModes,
            Set<String> hologramPinnedNodeIds
    ) {
    }

    public static void render(GuiGraphics gfx, Font font, RenderContext ctx) {
        CanvasViewport vp = ctx.viewport();
        gfx.fill(vp.viewX(), vp.viewY(), vp.viewX() + vp.viewWidth(), vp.viewY() + vp.viewHeight(), Theme.CANVAS_BG);

        gfx.enableScissor(vp.viewX(), vp.viewY(), vp.viewX() + vp.viewWidth(), vp.viewY() + vp.viewHeight());

        if (ctx.showGrid()) {
            drawGrid(gfx, vp);
        }

        CanvasGeometry.FlowHighlight flowHighlight = CanvasGeometry.computeFlowHighlight(
                ctx.graph(), ctx.hoveredNodeId(), ctx.hoveredEdgeId(), ctx.hoveredPort()
        );

        PoseStack pose = gfx.pose();
        pose.pushPose();
        pose.translate((float) vp.centerScreenX(), (float) vp.centerScreenY(), 0f);
        pose.scale((float) vp.zoom(), (float) vp.zoom(), 1f);
        pose.translate((float) -vp.camX(), (float) -vp.camY(), 0f);

        // 1. Groups behind nodes
        for (PlanNode node : ctx.graph().nodes().values()) {
            if (node instanceof GroupNode group && !ctx.graph().isHiddenByCollapsedGroup(group.id())) {
                drawGroupNode(gfx, font, group, ctx);
            }
        }

        // 2. Edges
        List<OrthogonalWireRouter.Rect> obstacles = ctx.orthogonalRouting()
                ? OrthogonalWireRouter.collectObstacles(ctx.graph())
                : List.of();
        List<OrthogonalWireRouter.Segment> priorSegments = new ArrayList<>();

        for (PlanEdge edge : ctx.graph().edges().values()) {
            Optional<EdgeEndpoints> ptsOpt = CanvasGeometry.resolveEdgeEndpoints(ctx.graph(), edge);
            if (ptsOpt.isEmpty()) {
                continue;
            }
            EdgeEndpoints pts = ptsOpt.get();
            boolean selected = edge.id().equals(ctx.selectedEdgeId());
            boolean hovered = edge.id().equals(ctx.hoveredEdgeId());
            boolean inFlow = flowHighlight.isActive() && flowHighlight.edgeIds().contains(edge.id());
            boolean dimmedByFlow = flowHighlight.isActive() && !inFlow && !selected;
            boolean deficit = OrthogonalWireRouter.isEdgeDeficit(ctx.graph(), edge, ctx.solveResult());

            int color = deficit ? Theme.RED_INK : ItemFluidIconRenderer.resolveResourceColor(edge.resource());
            if (selected) {
                color = Theme.ACCENT_TEAL;
            } else if (hovered) {
                color = 0xFFFFFFFF;
            } else if (dimmedByFlow) {
                color = Theme.withAlpha(color, 0x45);
            }
            Double flowVal = (ctx.solveResult() != null && ctx.solveResult().isSolved())
                    ? ctx.solveResult().edgeFlows().get(edge.id())
                    : null;
            float flowBoost = flowVal != null && flowVal > 0 ? Math.min(2.0f, (float) (Math.log10(1.0 + flowVal) * 0.65)) : 0.0f;
            float thickness = (selected || hovered) ? 6.2f : (inFlow ? 5.6f : (dimmedByFlow ? 3.0f : 4.2f + flowBoost));
            List<Vec2> wirePoints;
            if (ctx.orthogonalRouting()) {
                List<Vec2> routed = OrthogonalWireRouter.route(pts.start(), pts.end(), obstacles);
                wirePoints = OrthogonalWireRouter.applyHops(routed, priorSegments);
                OrthogonalWireRouter.recordSegments(routed, priorSegments);
            } else {
                wirePoints = CanvasGeometry.sampleBezier(pts.start(), pts.end(), 24);
            }
            drawWire(pose, wirePoints, color, thickness);

            if (ctx.viewport().zoom() >= 0.50) {
                Vec2 mid = wireMidpoint(wirePoints, pts.start(), pts.end());
                drawWireBadge(gfx, font, edge, mid, flowVal, color, dimmedByFlow, deficit);
            }
        }

        // Unconnected port stubs (short coloured tabs with an arrow at the card edge)
        drawUnconnectedPortStubs(pose, ctx);

        // 3. Live wiring preview
        if (ctx.wiringSourcePort() != null) {
            PortHit src = ctx.wiringSourcePort();
            Vec2 start = src.worldPos();
            Vec2 end = new Vec2(ctx.mouseWorldX(), ctx.mouseWorldY());
            if (src.port().direction().name().equals("INPUT")) {
                Vec2 tmp = start;
                start = end;
                end = tmp;
            }
            List<Vec2> previewPoints = ctx.orthogonalRouting()
                    ? OrthogonalWireRouter.route(start, end, obstacles)
                    : CanvasGeometry.sampleBezier(start, end, 24);
            drawWire(pose, previewPoints, ItemFluidIconRenderer.resolveResourceColor(src.port().resource()), 4.8f);
        }

        // 4. Process nodes and sticky notes
        for (PlanNode node : ctx.graph().nodes().values()) {
            if (node instanceof GroupNode || ctx.graph().isHiddenByCollapsedGroup(node.id())) {
                continue;
            }
            if (node instanceof ProcessNode proc) {
                CardRenderer.drawProcessNode(gfx, font, proc, ctx, flowHighlight);
            } else if (node instanceof StickyNoteNode note) {
                drawStickyNote(gfx, font, note, ctx);
            }
        }

        // 5. Marquee selection box
        if (ctx.marqueeWorldBounds() != null) {
            double[] m = ctx.marqueeWorldBounds();
            int x1 = (int) Math.floor(Math.min(m[0], m[2]));
            int y1 = (int) Math.floor(Math.min(m[1], m[3]));
            int x2 = (int) Math.ceil(Math.max(m[0], m[2]));
            int y2 = (int) Math.ceil(Math.max(m[1], m[3]));
            gfx.fill(x1, y1, x2, y2, Theme.MARQUEE_FILL);
            drawOutline(gfx, x1, y1, x2 - x1, y2 - y1, Theme.MARQUEE_BORDER);
        }

        pose.popPose();
        gfx.disableScissor();

        MinimapBounds mm = computeMinimapBounds(ctx.graph(), vp);
        if (mm != null) {
            drawMinimap(gfx, ctx, mm);
        }
    }

    public record MinimapBounds(
            int x,
            int y,
            int w,
            int h,
            double worldMinX,
            double worldMinY,
            double worldMaxX,
            double worldMaxY
    ) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }

        public double screenToWorldX(double sx) {
            double t = Math.max(0.0, Math.min(1.0, (sx - x) / w));
            return worldMinX + t * (worldMaxX - worldMinX);
        }

        public double screenToWorldY(double sy) {
            double t = Math.max(0.0, Math.min(1.0, (sy - y) / h));
            return worldMinY + t * (worldMaxY - worldMinY);
        }
    }

    public static @Nullable MinimapBounds computeMinimapBounds(PlanGraph graph, CanvasViewport vp) {
        if (vp.viewWidth() < 260 || vp.viewHeight() < 180) {
            return null;
        }
        int mw = Math.min(148, Math.max(96, vp.viewWidth() / 5));
        int mh = Math.min(98, Math.max(68, vp.viewHeight() / 5));
        int mx = vp.viewX() + vp.viewWidth() - mw - 10;
        int my = vp.viewY() + vp.viewHeight() - mh - 10;

        double viewLeft = vp.screenToWorldX(vp.viewX());
        double viewRight = vp.screenToWorldX(vp.viewX() + vp.viewWidth());
        double viewTop = vp.screenToWorldY(vp.viewY());
        double viewBottom = vp.screenToWorldY(vp.viewY() + vp.viewHeight());

        double minX = viewLeft;
        double minY = viewTop;
        double maxX = viewRight;
        double maxY = viewBottom;

        for (PlanNode node : graph.nodes().values()) {
            if (graph.isHiddenByCollapsedGroup(node.id())) {
                continue;
            }
            minX = Math.min(minX, node.x());
            minY = Math.min(minY, node.y());
            maxX = Math.max(maxX, node.x() + CanvasGeometry.visualWidth(node));
            maxY = Math.max(maxY, node.y() + CanvasGeometry.visualHeight(node));
        }

        double padX = Math.max(120.0, (maxX - minX) * 0.12);
        double padY = Math.max(80.0, (maxY - minY) * 0.12);
        minX -= padX;
        maxX += padX;
        minY -= padY;
        maxY += padY;

        // Preserve aspect ratio inside minimap
        double worldW = Math.max(1.0, maxX - minX);
        double worldH = Math.max(1.0, maxY - minY);
        double mapAspect = (double) mw / mh;
        if (worldW / worldH > mapAspect) {
            double targetH = worldW / mapAspect;
            double cy = (minY + maxY) * 0.5;
            minY = cy - targetH * 0.5;
            maxY = cy + targetH * 0.5;
        } else {
            double targetW = worldH * mapAspect;
            double cx = (minX + maxX) * 0.5;
            minX = cx - targetW * 0.5;
            maxX = cx + targetW * 0.5;
        }

        return new MinimapBounds(mx, my, mw, mh, minX, minY, maxX, maxY);
    }

    private static void drawMinimap(GuiGraphics gfx, RenderContext ctx, MinimapBounds mm) {
        gfx.fill(mm.x(), mm.y(), mm.x() + mm.w(), mm.y() + mm.h(), 0xDD0B1017);
        drawOutline(gfx, mm.x(), mm.y(), mm.w(), mm.h(), Theme.BAR_BORDER);

        gfx.enableScissor(mm.x() + 1, mm.y() + 1, mm.x() + mm.w() - 1, mm.y() + mm.h() - 1);
        double spanX = Math.max(1.0, mm.worldMaxX() - mm.worldMinX());
        double spanY = Math.max(1.0, mm.worldMaxY() - mm.worldMinY());

        // Groups first
        for (PlanNode node : ctx.graph().nodes().values()) {
            if (node instanceof GroupNode group && !ctx.graph().isHiddenByCollapsedGroup(group.id())) {
                int x1 = mm.x() + (int) Math.round((group.x() - mm.worldMinX()) / spanX * mm.w());
                int y1 = mm.y() + (int) Math.round((group.y() - mm.worldMinY()) / spanY * mm.h());
                int w = Math.max(4, (int) Math.round(CanvasGeometry.visualWidth(group) / spanX * mm.w()));
                int h = Math.max(4, (int) Math.round(CanvasGeometry.visualHeight(group) / spanY * mm.h()));
                gfx.fill(x1, y1, x1 + w, y1 + h, Theme.withAlpha(group.color(), 0x44));
                drawOutline(gfx, x1, y1, w, h, Theme.withAlpha(group.color(), 0xAA));
            }
        }

        // Foreground nodes
        for (PlanNode node : ctx.graph().nodes().values()) {
            if (node instanceof GroupNode || ctx.graph().isHiddenByCollapsedGroup(node.id())) {
                continue;
            }
            int x1 = mm.x() + (int) Math.round((node.x() - mm.worldMinX()) / spanX * mm.w());
            int y1 = mm.y() + (int) Math.round((node.y() - mm.worldMinY()) / spanY * mm.h());
            int w = Math.max(3, (int) Math.round(CanvasGeometry.visualWidth(node) / spanX * mm.w()));
            int h = Math.max(3, (int) Math.round(CanvasGeometry.visualHeight(node) / spanY * mm.h()));
            int color = node.id().equals(ctx.activeSearchNodeId())
                    ? 0xFFFBBF24
                    : (ctx.searchMatchedNodeIds().contains(node.id())
                    ? Theme.ACCENT_AMBER
                    : (ctx.selectedNodeIds().contains(node.id())
                    ? Theme.ACCENT_TEAL
                    : (node instanceof ProcessNode p && p.isVirtual() ? Theme.ACCENT_AMBER
                    : (node instanceof StickyNoteNode ? 0xFFFDE68A : 0xFF64748B))));
            gfx.fill(x1, y1, x1 + w, y1 + h, color);
        }

        // Current viewport rectangle
        CanvasViewport vp = ctx.viewport();
        double vLeft = vp.screenToWorldX(vp.viewX());
        double vRight = vp.screenToWorldX(vp.viewX() + vp.viewWidth());
        double vTop = vp.screenToWorldY(vp.viewY());
        double vBottom = vp.screenToWorldY(vp.viewY() + vp.viewHeight());
        int vx1 = mm.x() + (int) Math.round((vLeft - mm.worldMinX()) / spanX * mm.w());
        int vy1 = mm.y() + (int) Math.round((vTop - mm.worldMinY()) / spanY * mm.h());
        int vx2 = mm.x() + (int) Math.round((vRight - mm.worldMinX()) / spanX * mm.w());
        int vy2 = mm.y() + (int) Math.round((vBottom - mm.worldMinY()) / spanY * mm.h());
        int vw = Math.max(4, vx2 - vx1);
        int vh = Math.max(4, vy2 - vy1);
        gfx.fill(vx1, vy1, vx1 + vw, vy1 + vh, 0x222DD4BF);
        drawOutline(gfx, vx1, vy1, vw, vh, Theme.ACCENT_TEAL);

        gfx.disableScissor();
    }

    private static void drawGrid(GuiGraphics gfx, CanvasViewport vp) {
        // EN: Sparse dot grid over dark charcoal canvas (GTNH Planner style).
        // PT: Grade esparsa de pontos sobre fundo carvão escuro (estilo GTNH Planner).
        // ZH: 深炭灰画布上的稀疏点阵网格（GTNH Planner 风格）。
        double step = 24.0;
        while (step * vp.zoom() < 12.0) {
            step *= 2.0;
        }

        double left = vp.screenToWorldX(vp.viewX());
        double right = vp.screenToWorldX(vp.viewX() + vp.viewWidth());
        double top = vp.screenToWorldY(vp.viewY());
        double bottom = vp.screenToWorldY(vp.viewY() + vp.viewHeight());

        double startX = Math.floor(left / step) * step;
        double startY = Math.floor(top / step) * step;
        int dotSize = vp.zoom() >= 1.25 ? 2 : 1;

        for (double wy = startY; wy <= bottom; wy += step) {
            int sy = (int) Math.round(vp.worldToScreenY(wy));
            boolean originY = Math.abs(wy) < 0.001;
            for (double wx = startX; wx <= right; wx += step) {
                int sx = (int) Math.round(vp.worldToScreenX(wx));
                boolean origin = originY && Math.abs(wx) < 0.001;
                int color = origin ? Theme.CANVAS_ORIGIN_DOT : Theme.CANVAS_DOT;
                int sz = origin ? Math.max(2, dotSize + 1) : dotSize;
                gfx.fill(sx, sy, sx + sz, sy + sz, color);
            }
        }
    }

    private static void drawGroupNode(GuiGraphics gfx, Font font, GroupNode group, RenderContext ctx) {
        int x = (int) Math.round(group.x());
        int y = (int) Math.round(group.y());
        int w = (int) Math.round(CanvasGeometry.visualWidth(group));
        int h = (int) Math.round(CanvasGeometry.visualHeight(group));

        boolean selected = ctx.selectedNodeIds().contains(group.id());
        int fill = Theme.withAlpha(group.color(), group.collapsed() ? 0xDD : 0x33);
        int headerFill = Theme.withAlpha(group.color(), 0xCC);
        int border = selected ? Theme.NODE_SELECTED_BORDER : Theme.withAlpha(group.color(), 0xCC);

        gfx.fill(x, y, x + w, y + h, fill);
        gfx.fill(x, y, x + w, y + (int) GroupNode.HEADER_HEIGHT, headerFill);
        drawOutline(gfx, x, y, w, h, border);

        if (ctx.viewport().zoom() >= 0.30) {
            String toggle = group.collapsed() ? "[+]" : "[-]";
            String label = toggle + " " + group.title();
            if (group.collapsed()) {
                label += " (" + group.childNodeIds().size() + ")";
            }
            String trimmed = font.plainSubstrByWidth(label, Math.max(20, w - 10));
            gfx.drawString(font, trimmed, x + 6, y + 8, Theme.TEXT_PRIMARY, false);
        }
    }

    private static void drawWireBadge(
            GuiGraphics gfx,
            Font font,
            PlanEdge edge,
            Vec2 mid,
            @Nullable Double flow,
            int wireColor,
            boolean dimmed,
            boolean deficit
    ) {
        String flowText = (flow != null && flow > 1e-6)
                ? (edge.resource().kind() == ResourceKind.FLUID
                        ? AMOUNT_FMT.format(flow) + "mB/s"
                        : AMOUNT_FMT.format(flow) + "/s")
                : (deficit ? "!" : "");
        int iconSize = 12;
        int fw = flowText.isEmpty() ? 0 : font.width(flowText);
        int padX = 3;
        int pillW = padX * 2 + iconSize + (fw > 0 ? 3 + fw : 0);
        int pillH = 16;
        int px = (int) Math.round(mid.x() - pillW * 0.5);
        int py = (int) Math.round(mid.y() - pillH * 0.5);

        gfx.fill(px, py, px + pillW, py + pillH, dimmed ? 0x880D1117 : 0xEE0D1117);
        drawOutline(gfx, px, py, pillW, pillH, dimmed ? Theme.withAlpha(wireColor, 0x55) : wireColor);
        ItemFluidIconRenderer.render(gfx, edge.resource(), px + padX, py + 2, iconSize);
        if (fw > 0) {
            gfx.drawString(font, flowText, px + padX + iconSize + 3, py + 4, deficit ? 0xFFEF4444 : wireColor, false);
        }
    }

    private static void drawStickyNote(GuiGraphics gfx, Font font, StickyNoteNode note, RenderContext ctx) {
        int x = (int) Math.round(note.x());
        int y = (int) Math.round(note.y());
        int w = (int) Math.round(note.width());
        int h = (int) Math.round(note.height());

        boolean selected = ctx.selectedNodeIds().contains(note.id());
        int bg = Theme.withAlpha(note.color(), 0xE8);
        int headerBg = darken(note.color(), 0.78f);
        int border = selected ? Theme.NODE_SELECTED_BORDER : darken(note.color(), 0.55f);

        gfx.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x44000000);
        gfx.fill(x, y, x + w, y + h, bg);
        gfx.fill(x, y, x + w, y + 20, headerBg);
        drawOutline(gfx, x, y, w, h, border);

        if (ctx.viewport().zoom() < 0.38) {
            return;
        }
        String title = font.plainSubstrByWidth(note.title().isBlank() ? "Note" : note.title(), Math.max(16, w - 12));
        gfx.drawString(font, title, x + 6, y + 6, 0xFF1E293B, false);

        List<FormattedCharSequence> lines = font.split(Component.literal(note.text()), Math.max(20, w - 12));
        int lineY = y + 25;
        for (FormattedCharSequence line : lines) {
            if (lineY + 9 > y + h - 4) {
                break;
            }
            gfx.drawString(font, line, x + 6, lineY, 0xFF0F172A, false);
            lineY += 10;
        }
    }

    private static Vec2 wireMidpoint(List<Vec2> points, Vec2 fallbackStart, Vec2 fallbackEnd) {
        if (points.size() < 2) {
            return new Vec2((fallbackStart.x() + fallbackEnd.x()) * 0.5, (fallbackStart.y() + fallbackEnd.y()) * 0.5);
        }
        if (points.size() <= 6) {
            int seg = (points.size() - 1) / 2;
            Vec2 a = points.get(seg);
            Vec2 b = points.get(seg + 1);
            return new Vec2((a.x() + b.x()) * 0.5, (a.y() + b.y()) * 0.5);
        }
        return points.get(points.size() / 2);
    }

    private static void drawUnconnectedPortStubs(PoseStack pose, RenderContext ctx) {
        java.util.Set<String> connected = new java.util.HashSet<>();
        for (PlanEdge e : ctx.graph().edges().values()) {
            connected.add(e.fromNodeId() + ":" + e.fromPortId());
            connected.add(e.toNodeId() + ":" + e.toPortId());
        }
        for (PlanNode node : ctx.graph().nodes().values()) {
            if (!(node instanceof ProcessNode proc) || proc.isExternalIo() || ctx.graph().isHiddenByCollapsedGroup(node.id())) {
                continue;
            }
            for (ResourcePort in : proc.inputs()) {
                if (in.catalyst() || connected.contains(proc.id() + ":" + in.id())) {
                    continue;
                }
                Vec2 p = CanvasGeometry.portWorldPos(proc, in);
                int col = ItemFluidIconRenderer.resolveResourceColor(in.resource());
                drawWire(pose, List.of(new Vec2(p.x() - 14.0, p.y()), p), Theme.withAlpha(col, 0xCC), 4.0f);
            }
            for (ResourcePort out : proc.outputs()) {
                if (connected.contains(proc.id() + ":" + out.id())) {
                    continue;
                }
                Vec2 p = CanvasGeometry.portWorldPos(proc, out);
                int col = ItemFluidIconRenderer.resolveResourceColor(out.resource());
                drawWire(pose, List.of(p, new Vec2(p.x() + 14.0, p.y())), Theme.withAlpha(col, 0xCC), 4.0f);
            }
        }
    }

    private static void drawWire(PoseStack pose, List<Vec2> points, int argb, float width) {
        if (points.size() < 2) {
            return;
        }
        Matrix4f matrix = pose.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        // Dark outer casing for crisp contrast over charcoal background
        int casing = (Math.min(0xB8, (argb >>> 24) & 0xFF) << 24) | 0x00111827;
        drawPolylineStrip(matrix, points, casing, width + 2.4f);
        drawPolylineStrip(matrix, points, argb, width);

        // Triangular arrowheads at regular intervals along segments
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        double arrowStep = 68.0;
        int fillCol = Theme.mix(0xFFFFFFFF, argb, 0.25f);
        int a = (fillCol >>> 24) & 0xFF;
        int r = (fillCol >>> 16) & 0xFF;
        int g = (fillCol >>> 8) & 0xFF;
        int b = fillCol & 0xFF;
        int ca = (casing >>> 24) & 0xFF;

        builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean anyArrow = false;
        for (int i = 0; i < points.size() - 1; i++) {
            Vec2 segA = points.get(i);
            Vec2 segB = points.get(i + 1);
            double vx = segB.x() - segA.x();
            double vy = segB.y() - segA.y();
            double len = Math.hypot(vx, vy);
            if (len < 12.0) {
                continue;
            }
            double ux = vx / len;
            double uy = vy / len;
            double px = -uy;
            double py = ux;

            int count = Math.max(1, (int) Math.floor(len / arrowStep));
            for (int k = 1; k <= count; k++) {
                double t = k / (count + 1.0);
                double mx = segA.x() + vx * t;
                double my = segA.y() + vy * t;

                // Dark border triangle
                emitArrow(builder, matrix, mx, my, ux, uy, px, py, 6.2f, 5.2f, 0x11, 0x18, 0x27, ca);
                // Bright inner triangle
                emitArrow(builder, matrix, mx, my, ux, uy, px, py, 4.6f, 3.8f, r, g, b, a);
                anyArrow = true;
            }
        }
        if (anyArrow) {
            BufferUploader.drawWithShader(builder.end());
        } else {
            builder.discard();
        }
        RenderSystem.disableBlend();
    }

    private static void emitArrow(
            BufferBuilder builder, Matrix4f matrix,
            double mx, double my, double ux, double uy, double px, double py,
            float forward, float wing, int r, int g, int b, int a
    ) {
        float tipX = (float) (mx + ux * forward);
        float tipY = (float) (my + uy * forward);
        float leftX = (float) (mx - ux * (forward * 0.65f) + px * wing);
        float leftY = (float) (my - uy * (forward * 0.65f) + py * wing);
        float rightX = (float) (mx - ux * (forward * 0.65f) - px * wing);
        float rightY = (float) (my - uy * (forward * 0.65f) - py * wing);
        builder.vertex(matrix, tipX, tipY, 0f).color(r, g, b, a).endVertex();
        builder.vertex(matrix, leftX, leftY, 0f).color(r, g, b, a).endVertex();
        builder.vertex(matrix, rightX, rightY, 0f).color(r, g, b, a).endVertex();
    }

    private static void drawPolylineStrip(Matrix4f matrix, List<Vec2> points, int argb, float width) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < points.size(); i++) {
            Vec2 curr = points.get(i);
            Vec2 prev = i == 0 ? curr : points.get(i - 1);
            Vec2 next = i == points.size() - 1 ? curr : points.get(i + 1);
            double tx = next.x() - prev.x();
            double ty = next.y() - prev.y();
            double len = Math.hypot(tx, ty);
            if (len < 1e-6) {
                len = 1.0;
            }
            double nx = -ty / len * (width * 0.5);
            double ny = tx / len * (width * 0.5);
            builder.vertex(matrix, (float) (curr.x() + nx), (float) (curr.y() + ny), 0f).color(r, g, b, a).endVertex();
            builder.vertex(matrix, (float) (curr.x() - nx), (float) (curr.y() - ny), 0f).color(r, g, b, a).endVertex();
        }
        BufferUploader.drawWithShader(builder.end());
    }

    private static void drawOutline(GuiGraphics gfx, int x, int y, int w, int h, int color) {
        gfx.fill(x, y, x + w, y + 1, color);
        gfx.fill(x, y + h - 1, x + w, y + h, color);
        gfx.fill(x, y, x + 1, y + h, color);
        gfx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, Math.round(((argb >>> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((argb >>> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
