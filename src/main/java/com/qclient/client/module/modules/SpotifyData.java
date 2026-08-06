package com.qclient.client.module.modules;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Scanner;

/**
 * Local Spotify data source using the Windows System Media Transport Controls (SMTC).
 * Spawns a PowerShell script that polls the current media session and streams
 * track info / progress / album art / audio peak level on stdout. Only works on Windows.
 */
public final class SpotifyData {

    public static volatile String title = null;
    public static volatile String artist = "";
    public static volatile boolean playing = false;
    public static volatile long progressMs = 0;
    public static volatile long durationMs = 0;
    public static volatile long updatedAt = 0;
    public static volatile int level = 0;
    public static volatile Identifier albumTex = null;

    private static final String SCRIPT =
        "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8\n" +
        "Add-Type -AssemblyName System.Runtime.WindowsRuntime\n" +
        "$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]\n" +
        "$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]\n" +
        "$null = [Windows.Storage.Streams.DataReader,Windows.Storage.Streams,ContentType=WindowsRuntime]\n" +
        "$null = [Windows.Storage.Streams.IInputStream,Windows.Storage.Streams,ContentType=WindowsRuntime]\n" +
        "$audioCode = @'\n" +
        "using System;\n" +
        "using System.Runtime.InteropServices;\n" +
        "public class AudioPeak {\n" +
        "  [ComImport, Guid(\"BCDE0395-E52F-467C-8E3D-C4579291692E\")]\n" +
        "  private class MMDeviceEnumerator {}\n" +
        "  private enum EDataFlow { eRender, eCapture, eAll }\n" +
        "  private enum ERole { eConsole, eMultimedia, eCommunications }\n" +
        "  [Guid(\"A95664D2-9614-4F35-A746-DE8DB63617E6\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
        "  private interface IMMDeviceEnumerator {\n" +
        "    int EnumAudioEndpoints(EDataFlow dataFlow, int dwStateMask, IntPtr ppDevices);\n" +
        "    int GetDefaultAudioEndpoint(EDataFlow dataFlow, ERole role, out IMMDevice ppEndpoint);\n" +
        "  }\n" +
        "  [Guid(\"D666063F-1587-4E43-81F1-B948E807363F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
        "  private interface IMMDevice {\n" +
        "    int Activate(ref Guid iid, int dwClsCtx, IntPtr pActivationParams, [MarshalAs(UnmanagedType.Interface)] out object ppInterface);\n" +
        "  }\n" +
        "  [Guid(\"C02216F6-8C67-4B5B-9D00-D008E73E0064\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
        "  private interface IAudioMeterInformation {\n" +
        "    int GetPeakValue(out float pfPeak);\n" +
        "  }\n" +
        "  public static float GetPeak() {\n" +
        "    var enumerator = (IMMDeviceEnumerator)(new MMDeviceEnumerator());\n" +
        "    IMMDevice device;\n" +
        "    if (enumerator.GetDefaultAudioEndpoint(EDataFlow.eRender, ERole.eMultimedia, out device) != 0) return 0;\n" +
        "    Guid iid = typeof(IAudioMeterInformation).GUID;\n" +
        "    object obj;\n" +
        "    if (device.Activate(ref iid, 23, IntPtr.Zero, out obj) != 0) return 0;\n" +
        "    float peak;\n" +
        "    ((IAudioMeterInformation)obj).GetPeakValue(out peak);\n" +
        "    return peak;\n" +
        "  }\n" +
        "}\n" +
        "'@\n" +
        "try { Add-Type -TypeDefinition $audioCode } catch {}\n" +
        "$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]\n" +
        "function Await($t, $rt) {\n" +
        "  $m = $asTaskGeneric.MakeGenericMethod($rt)\n" +
        "  $nt = $m.Invoke($null, @($t))\n" +
        "  $nt.Wait(-1) | Out-Null\n" +
        "  $nt.Result\n" +
        "}\n" +
        "$mgrType  = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]\n" +
        "$propType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]\n" +
        "$lastKey = ''\n" +
        "$lastThumbFile = ''\n" +
        "while ($true) {\n" +
        "  try {\n" +
        "    $mgr = Await ($mgrType::RequestAsync()) $mgrType\n" +
        "    $s = $mgr.GetCurrentSession()\n" +
        "    if ($s -and $s.SourceAppUserModelId -like '*spotify*') {\n" +
        "      $p  = Await ($s.TryGetMediaPropertiesAsync()) $propType\n" +
        "      $pb = $s.GetPlaybackInfo()\n" +
        "      $tl = $s.GetTimelineProperties()\n" +
        "      $on = ($pb.PlaybackStatus.ToString() -eq 'Playing')\n" +
        "      $bass = 0\n" +
        "      try { $bass = [int]([Math]::Min(100, [Math]::Max(0, [AudioPeak]::GetPeak() * 140))) } catch { $bass = 0 }\n" +
        "      $thumbFile = ''\n" +
        "      $key = \"$($p.Title)|$($p.Artist)\"\n" +
        "      if ($key -eq $lastKey -and $lastThumbFile -and [System.IO.File]::Exists($lastThumbFile)) { $thumbFile = $lastThumbFile }\n" +
        "      elseif ($p.Thumbnail) {\n" +
        "        try {\n" +
        "          $streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]\n" +
        "          $stream = Await ($p.Thumbnail.OpenReadAsync()) $streamType\n" +
        "          $reader = [Windows.Storage.Streams.DataReader,Windows.Storage.Streams,ContentType=WindowsRuntime]::new([Windows.Storage.Streams.IInputStream]$stream)\n" +
        "          $loadOp = $reader.LoadAsync([uint32]$stream.Size)\n" +
        "          $m2 = $asTaskGeneric.MakeGenericMethod([System.UInt32])\n" +
        "          $nt2 = $m2.Invoke($null, @($loadOp))\n" +
        "          $nt2.Wait(-1) | Out-Null\n" +
        "          $bytes = New-Object byte[] $stream.Size\n" +
        "          $reader.ReadBytes($bytes)\n" +
        "          $reader.Dispose()\n" +
        "          $stream.Dispose()\n" +
        "          $thumbFile = Join-Path $env:TEMP 'bbq_spotify_thumb.bin'\n" +
        "          [System.IO.File]::WriteAllBytes($thumbFile, $bytes)\n" +
        "          $lastKey = $key\n" +
        "          $lastThumbFile = $thumbFile\n" +
        "        } catch { $thumbFile = '' }\n" +
        "      }\n" +
        "      Write-Output \"$($p.Title)|$($p.Artist)|$on|$([int]$tl.Position.TotalMilliseconds)|$([int]$tl.EndTime.TotalMilliseconds)|$thumbFile|$bass\"\n" +
        "    } else { Write-Output 'NONE' }\n" +
        "  } catch { Write-Output 'NONE' }\n" +
        "  [Console]::Out.Flush()\n" +
        "  Start-Sleep -Milliseconds 120\n" +
        "}\n";

    private static volatile boolean running = false;
    private static Process proc;
    private static String lastThumbKey = "";
    private static NativeImageBackedTexture currentAlbumTex;
    private static Identifier currentAlbumId;
    private static long texCounter = 0;

    private SpotifyData() {}

    public static void start() {
        if (running) return;
        running = true;
        Thread t = new Thread(() -> {
            try {
                File tmp = File.createTempFile("bbq_smtc", ".ps1");
                tmp.deleteOnExit();
                Files.write(tmp.toPath(), SCRIPT.getBytes(StandardCharsets.UTF_8));

                proc = new ProcessBuilder(
                        "powershell.exe", "-NoProfile", "-NonInteractive",
                        "-ExecutionPolicy", "Bypass", "-File", tmp.getAbsolutePath())
                        .redirectErrorStream(true)
                        .start();

                BufferedReader br = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null && running) parse(line.trim());
            } catch (Throwable ignored) {
            } finally {
                running = false;
            }
        }, "spotify-local");
        t.setDaemon(true);
        t.start();
    }

    public static void stop() {
        running = false;
        if (proc != null) {
            proc.destroy();
            proc = null;
        }
    }

    private static void parse(String line) {
        if (line.equals("NONE") || line.isEmpty()) {
            title = null;
            playing = false;
            return;
        }
        String[] p = line.split("\\|", 7);
        if (p.length < 2) return;
        long now = System.currentTimeMillis();
        boolean same = p[0].equals(title) && p[1].equals(artist);
        boolean on = p.length > 2 && p[2].equalsIgnoreCase("True");
        long incoming = p.length > 3 ? num(p[3]) : 0;
        long current = progressMs;
        if (same && playing && updatedAt > 0) current += now - updatedAt;
        if (same && on && incoming <= current + 900) incoming = current;
        long duration = p.length > 4 ? num(p[4]) : 0;
        if (duration > 0) incoming = Math.min(incoming, duration);
        title = p[0];
        artist = p[1];
        playing = on;
        progressMs = incoming;
        durationMs = duration;
        updatedAt = now;
        level = p.length > 6 ? (int) Math.max(0, Math.min(100, num(p[6]))) : 0;

        if (p.length > 5) {
            String thumbKey = p[0] + "|" + p[1];
            if (!thumbKey.equals(lastThumbKey) || albumTex == null) {
                loadAlbumArt(p[5], thumbKey);
            }
        }
    }

    private static void loadAlbumArt(String path, String key) {
        if (key.equals(lastThumbKey) && albumTex != null) return;
        lastThumbKey = key;

        new Thread(() -> {
            try {
                if (path != null && !path.isBlank() && new File(path).isFile()) {
                    if (loadLocalAlbumArt(path)) return;
                }

                String term = java.net.URLEncoder.encode((artist + " " + title), "UTF-8");

                URL url = new URL("https://api.deezer.com/search?q=" + term);
                HttpURLConnection con = (HttpURLConnection) url.openConnection();
                con.setRequestProperty("User-Agent", "Mozilla/5.0");
                InputStream in = con.getInputStream();
                Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A");
                String response = scanner.hasNext() ? scanner.next() : "";
                in.close();

                String imgUrl = null;
                try {
                    JsonObject root = JsonParser.parseString(response).getAsJsonObject();
                    JsonArray data = root.getAsJsonArray("data");
                    if (data != null && data.size() > 0) {
                        JsonObject first = data.get(0).getAsJsonObject();
                        if (first.has("album")) {
                            JsonObject album = first.getAsJsonObject("album");
                            if (album.has("cover_medium")) {
                                imgUrl = album.get("cover_medium").getAsString();
                            } else if (album.has("cover")) {
                                imgUrl = album.get("cover").getAsString();
                            }
                        }
                    }
                } catch (Exception e) {
                    return;
                }

                if (imgUrl != null) {
                    URL texUrl = new URL(imgUrl);
                    HttpURLConnection texCon = (HttpURLConnection) texUrl.openConnection();
                    texCon.setRequestProperty("User-Agent", "Mozilla/5.0");
                    InputStream is = texCon.getInputStream();

                    BufferedImage bimg = javax.imageio.ImageIO.read(is);
                    is.close();
                    if (bimg == null) {
                        return;
                    }
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    javax.imageio.ImageIO.write(bimg, "png", baos);
                    registerAlbumTexture(new ByteArrayInputStream(baos.toByteArray()));
                }
            } catch (Throwable t) {
            }
        }, "spotify-thumb").start();
    }

    private static boolean loadLocalAlbumArt(String path) {
        try {
            BufferedImage bimg = javax.imageio.ImageIO.read(new File(path));
            if (bimg == null) return false;

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(bimg, "png", baos);
            registerAlbumTexture(new ByteArrayInputStream(baos.toByteArray()));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void registerAlbumTexture(InputStream pngIs) {
        try {
            NativeImage img = NativeImage.read(pngIs);
            pngIs.close();

            MinecraftClient mc = MinecraftClient.getInstance();
            mc.execute(() -> {
                try {
                    NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "spotify_album", img);
                    Identifier id = Identifier.of("qclient", "spotify_album_" + (texCounter++));

                    NativeImageBackedTexture old = currentAlbumTex;
                    currentAlbumTex = tex;
                    currentAlbumId = id;
                    mc.getTextureManager().registerTexture(id, tex);
                    albumTex = id;
                    if (old != null) old.close();
                } catch (Throwable t) {
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
