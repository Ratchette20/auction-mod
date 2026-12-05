package net.ahmod.auctionhouse.client;

import net.ahmod.auctionhouse.client.gui.JobsScreen;
import net.ahmod.auctionhouse.job.JobsSyncPacket;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** Client-side copy of the job state received from the server. */
public class ClientJobData {

    public static int maxJobs = 2;
    public static List<JobsSyncPacket.Entry> jobs = new ArrayList<>();

    public static void handle(JobsSyncPacket m) {
        maxJobs = m.maxJobs;
        jobs = m.entries;
        if (m.open && !(Minecraft.getInstance().screen instanceof JobsScreen)) {
            Minecraft.getInstance().setScreen(new JobsScreen());
        }
    }

    public static long joinedCount() {
        return jobs.stream().filter(e -> e.joined).count();
    }
}
