package fr.lecandy.horamix;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Mesure le niveau sonore perçu d'un morceau.
 * Pour rester rapide sur un vieux téléphone, on ne décode que quelques extraits
 * répartis dans le morceau (8 × 4 s), découpés en blocs de 400 ms ; les blocs de
 * silence sont ignorés, comme dans la mesure de loudness des radios.
 */
final class Analyzer {
    private Analyzer() {}

    private static final int SEGMENTS = 8;
    private static final long SEGMENT_US = 4_000_000L;
    private static final long TIMEOUT_US = 10_000L;

    /** Niveau en dB (RMS avec seuils), ou NaN si le fichier ne peut pas être décodé. */
    static float measure(File f) {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(f.getAbsolutePath());
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat tf = ex.getTrackFormat(i);
                String mime = tf.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; fmt = tf; break; }
            }
            if (track < 0) return Float.NaN;
            ex.selectTrack(track);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            long durUs = fmt.containsKey(MediaFormat.KEY_DURATION) ? fmt.getLong(MediaFormat.KEY_DURATION) : 0;
            int rate = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(fmt, null, null, 0);
            codec.start();

            Acc acc = new Acc(rate);
            long[] starts;
            if (durUs > SEGMENTS * SEGMENT_US * 2) {
                starts = new long[SEGMENTS];
                long from = durUs / 10, to = durUs * 9 / 10 - SEGMENT_US;
                for (int s = 0; s < SEGMENTS; s++) starts[s] = from + (to - from) * s / (SEGMENTS - 1);
            } else {
                starts = new long[]{0};
            }
            for (long st : starts) {
                long stop = starts.length == 1 ? Long.MAX_VALUE : st + SEGMENT_US;
                if (st > 0) ex.seekTo(st, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                codec.flush();
                channels = decode(ex, codec, acc, st, stop, channels);
                acc.endSegment();
            }
            return acc.result();
        } catch (Throwable t) {
            return Float.NaN;
        } finally {
            if (codec != null) {
                try { codec.stop(); } catch (Throwable ignored) {}
                try { codec.release(); } catch (Throwable ignored) {}
            }
            try { ex.release(); } catch (Throwable ignored) {}
        }
    }

    @SuppressWarnings("deprecation")
    private static int decode(MediaExtractor ex, MediaCodec codec, Acc acc, long from, long stop, int channels) {
        ByteBuffer[] in = codec.getInputBuffers();
        ByteBuffer[] out = codec.getOutputBuffers();
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        boolean inputDone = false;
        int idle = 0;
        while (idle < 300) {
            if (!inputDone) {
                int ii = codec.dequeueInputBuffer(TIMEOUT_US);
                if (ii >= 0) {
                    ByteBuffer b = in[ii];
                    b.clear();
                    int n = ex.readSampleData(b, 0);
                    long t = ex.getSampleTime();
                    if (n < 0 || t > stop) {
                        codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        inputDone = true;
                    } else {
                        codec.queueInputBuffer(ii, 0, n, t, 0);
                        ex.advance();
                    }
                }
            }
            int oi = codec.dequeueOutputBuffer(info, TIMEOUT_US);
            if (oi >= 0) {
                idle = 0;
                if (info.size > 0 && info.presentationTimeUs >= from) {
                    ByteBuffer ob = out[oi];
                    ob.position(info.offset);
                    ob.limit(info.offset + info.size);
                    ShortBuffer sb = ob.slice().order(ByteOrder.nativeOrder()).asShortBuffer();
                    acc.add(sb, Math.max(1, channels));
                }
                codec.releaseOutputBuffer(oi, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            } else if (oi == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                out = codec.getOutputBuffers();
            } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat of = codec.getOutputFormat();
                if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) acc.setRate(of.getInteger(MediaFormat.KEY_SAMPLE_RATE));
            } else {
                idle++;
            }
        }
        return channels;
    }

    /** Accumule les blocs de 400 ms (puissance moyenne, échantillons normalisés à 1). */
    private static final class Acc {
        private int blockFrames;
        private double sum;
        private int frames;
        private final List<Double> blocks = new ArrayList<>();

        Acc(int rate) { setRate(rate); }

        void setRate(int rate) { blockFrames = Math.max(1000, rate * 4 / 10); }

        void add(ShortBuffer sb, int ch) {
            int n = sb.remaining() / ch;
            for (int i = 0; i < n; i++) {
                double m = 0;
                for (int c = 0; c < ch; c++) m += sb.get() / 32768.0;
                m /= ch;
                sum += m * m;
                if (++frames >= blockFrames) {
                    blocks.add(sum / frames);
                    sum = 0;
                    frames = 0;
                }
            }
        }

        void endSegment() { sum = 0; frames = 0; }

        float result() {
            // Seuil absolu : on ignore le quasi-silence (< -60 dB)
            double abs = Math.pow(10, -60 / 10.0);
            double tot = 0;
            int n = 0;
            for (double b : blocks) if (b > abs) { tot += b; n++; }
            if (n == 0) return Float.NaN;
            // Seuil relatif : on ignore les passages 10 dB sous la moyenne
            double rel = tot / n * 0.1;
            double tot2 = 0;
            int n2 = 0;
            for (double b : blocks) if (b > abs && b > rel) { tot2 += b; n2++; }
            if (n2 == 0) return Float.NaN;
            return (float) (10 * Math.log10(tot2 / n2));
        }
    }
}
