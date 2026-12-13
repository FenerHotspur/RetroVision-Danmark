package dk.sefblood.retrovision;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.tv.TvContract;
import android.net.Uri;
import android.os.Build;

import java.io.OutputStream;
import java.util.List;

/** Android TV home screen: a "RetroVision Danmark" row (own channels) and Watch Next ("Fortsæt"). Launchers that ignore app rows simply don't show it. */
public final class TvHome {
    static long lastRun;

    public static String status = "ikke opdateret";

    public static Intent playIntent(Context c, Item it) {
        Intent i = new Intent(c, MainActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.setData(Uri.parse("retrovision://play/" + Uri.encode(it.key())));
        i.putExtra("play", it.toJson().toString());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    public static void update(Context ctx, List<Item> rv, List<Item> resume) {
        if (Build.VERSION.SDK_INT < 26) { status = "kræver Android 8+"; return; }
        long now = System.currentTimeMillis();
        if (now - lastRun < 5 * 60_000L) return;
        lastRun = now;
        try {
            ContentResolver cr = ctx.getContentResolver();
            long ch = ctx.getSharedPreferences("rv", 0).getLong("tvch", 0);
            if (ch != 0) {
                try (android.database.Cursor c = cr.query(TvContract.buildChannelUri(ch), null, null, null, null)) { if (c == null || !c.moveToFirst()) ch = 0; }
            }
            if (ch == 0) {
                ContentValues cv = new ContentValues();
                cv.put(TvContract.Channels.COLUMN_TYPE, TvContract.Channels.TYPE_PREVIEW);
                cv.put(TvContract.Channels.COLUMN_DISPLAY_NAME, "RetroVision Danmark");
                cv.put(TvContract.Channels.COLUMN_APP_LINK_INTENT_URI, ctx.getPackageManager().getLeanbackLaunchIntentForPackage(ctx.getPackageName()) == null
                        ? new Intent(ctx, MainActivity.class).toUri(Intent.URI_INTENT_SCHEME)
                        : ctx.getPackageManager().getLeanbackLaunchIntentForPackage(ctx.getPackageName()).toUri(Intent.URI_INTENT_SCHEME));
                Uri u = cr.insert(TvContract.Channels.CONTENT_URI, cv);
                if (u == null) { status = "TV'ets launcher tillader ikke app-rækker"; return; }
                ch = ContentUris.parseId(u);
                ctx.getSharedPreferences("rv", 0).edit().putLong("tvch", ch).apply();
                Bitmap logo = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.icon);
                try (OutputStream os = cr.openOutputStream(TvContract.buildChannelLogoUri(ch))) { logo.compress(Bitmap.CompressFormat.PNG, 100, os); }
                try { TvContract.requestChannelBrowsable(ctx, ch); } catch (Exception ignored) { }
            }
            cr.delete(TvContract.buildPreviewProgramsUriForChannel(ch), null, null);
            int w = 0;
            for (Item it : rv) {
                ContentValues p = new ContentValues();
                p.put(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID, ch);
                p.put(TvContract.PreviewPrograms.COLUMN_TYPE, TvContract.PreviewPrograms.TYPE_CHANNEL);
                p.put(TvContract.PreviewPrograms.COLUMN_TITLE, "RV" + it.num + " · " + it.title);
                p.put(TvContract.PreviewPrograms.COLUMN_SHORT_DESCRIPTION, it.sub);
                if (!it.img.isEmpty()) p.put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI, it.img);
                p.put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, TvContract.PreviewPrograms.ASPECT_RATIO_16_9);
                p.put(TvContract.PreviewPrograms.COLUMN_INTENT_URI, playIntent(ctx, it).toUri(Intent.URI_INTENT_SCHEME));
                p.put(TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID, it.key());
                p.put(TvContract.PreviewPrograms.COLUMN_WEIGHT, 100 - w++);
                cr.insert(TvContract.PreviewPrograms.CONTENT_URI, p);
            }
            cr.delete(TvContract.WatchNextPrograms.CONTENT_URI, null, null);
            for (Item it : resume) {
                if ("live".equals(it.kind) || "rvch".equals(it.kind)) continue;
                ContentValues p = new ContentValues();
                p.put(TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE, TvContract.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE);
                p.put(TvContract.WatchNextPrograms.COLUMN_TYPE, TvContract.PreviewPrograms.TYPE_MOVIE);
                p.put(TvContract.WatchNextPrograms.COLUMN_TITLE, it.title);
                p.put(TvContract.WatchNextPrograms.COLUMN_SHORT_DESCRIPTION, it.sub);
                if (!it.img.isEmpty() && !it.img.startsWith("content://")) p.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI, it.img);
                p.put(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, TvContract.PreviewPrograms.ASPECT_RATIO_16_9);
                p.put(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS, now);
                p.put(TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, (int) Store.resumePos(it));
                p.put(TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS, (int) Store.resumeDur(it));
                p.put(TvContract.WatchNextPrograms.COLUMN_INTENT_URI, playIntent(ctx, it).toUri(Intent.URI_INTENT_SCHEME));
                p.put(TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID, it.key());
                cr.insert(TvContract.WatchNextPrograms.CONTENT_URI, p);
            }
            status = "opdateret · " + rv.size() + " kanaler, " + resume.size() + " i gang";
        } catch (Throwable e) {
            status = "ikke understøttet her (" + e.getClass().getSimpleName() + ")";
        }
    }
}
