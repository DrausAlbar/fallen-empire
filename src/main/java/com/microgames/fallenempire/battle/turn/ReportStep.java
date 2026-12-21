package com.microgames.fallenempire.battle.turn;

import org.springframework.stereotype.Component;

import com.microgames.fallenempire.battle.report.RoundReportWriter;

/** Informe: el tick se suma al informe de su ronda (RoundReportWriter). */
@Component
public class ReportStep implements TurnStep {

    private final RoundReportWriter reportWriter;

    public ReportStep(RoundReportWriter reportWriter) {
        this.reportWriter = reportWriter;
    }

    @Override
    public void run(TurnContext ctx) {
        reportWriter.write(ctx.battle, ctx.turn, ctx.turnGameSeconds, ctx.zoneList, ctx.snapshot, ctx.liveStacks,
                ctx.allLoadouts, ctx.orderLines, ctx.maneuvers, ctx.report);
    }
}
