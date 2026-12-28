using System;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Net.Http;
using System.Reflection;
using System.Runtime.CompilerServices;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

[assembly: AssemblyTitle("JavaCombat")]
[assembly: AssemblyDescription("JavaCombat 独立桌面游戏客户端（内置 WebView2 + Node.js 24 + JDK 27 判题环境）")]
[assembly: AssemblyCompany("JavaCombat Studio")]
[assembly: AssemblyProduct("JavaCombat")]
[assembly: AssemblyVersion("1.2.1.0")]
[assembly: AssemblyFileVersion("1.2.1.0")]

namespace JavaCombatDesktop
{
    static class NativeMethods
    {
        [DllImport("user32.dll")]
        public static extern bool SetProcessDPIAware();

        [DllImport("user32.dll")]
        public static extern bool SetProcessDpiAwarenessContext(IntPtr value);

        [DllImport("shcore.dll")]
        public static extern int SetProcessDpiAwareness(int value);

        [DllImport("dwmapi.dll")]
        public static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int attrValue, int attrSize);

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        public static extern IntPtr FindWindow(string lpClassName, string lpWindowName);

        [DllImport("user32.dll")]
        public static extern bool SetForegroundWindow(IntPtr hWnd);

        [DllImport("user32.dll")]
        public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);

        [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
        public static extern IntPtr CreateJobObject(IntPtr lpJobAttributes, string lpName);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool SetInformationJobObject(IntPtr hJob, int infoType, IntPtr lpJobObjectInfo, uint cbJobObjectInfoLength);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool AssignProcessToJobObject(IntPtr hJob, IntPtr hProcess);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool CloseHandle(IntPtr hObject);

        public static readonly IntPtr DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2 = (IntPtr)(-4);
        public const int SW_RESTORE = 9;
        public const int JobObjectExtendedLimitInformation = 9;
        public const uint JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE = 0x2000;

        [StructLayout(LayoutKind.Sequential)]
        public struct JOBOBJECT_BASIC_LIMIT_INFORMATION
        {
            public long PerProcessUserTimeLimit;
            public long PerJobUserTimeLimit;
            public uint LimitFlags;
            public UIntPtr MinimumWorkingSetSize;
            public UIntPtr MaximumWorkingSetSize;
            public uint ActiveProcessLimit;
            public UIntPtr Affinity;
            public uint PriorityClass;
            public uint SchedulingClass;
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct IO_COUNTERS
        {
            public ulong ReadOperationCount;
            public ulong WriteOperationCount;
            public ulong OtherOperationCount;
            public ulong ReadTransferCount;
            public ulong WriteTransferCount;
            public ulong OtherTransferCount;
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct JOBOBJECT_EXTENDED_LIMIT_INFORMATION
        {
            public JOBOBJECT_BASIC_LIMIT_INFORMATION BasicLimitInformation;
            public IO_COUNTERS IoInfo;
            public UIntPtr ProcessMemoryLimit;
            public UIntPtr JobMemoryLimit;
            public UIntPtr PeakProcessMemoryUsed;
            public UIntPtr PeakJobMemoryUsed;
        }

        public static void EnableHiDpi()
        {
            try
            {
                if (SetProcessDpiAwarenessContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2)) return;
            }
            catch { }
            try
            {
                // 2 = PROCESS_PER_MONITOR_DPI_AWARE (Windows 8.1 / early Windows 10)
                if (SetProcessDpiAwareness(2) == 0) return;
            }
            catch { }
            try { SetProcessDPIAware(); }
            catch { }
        }

        public static void EnableDarkTitlebar(IntPtr hwnd)
        {
            try
            {
                int useDark = 1;
                if (DwmSetWindowAttribute(hwnd, 20, ref useDark, sizeof(int)) != 0)
                {
                    DwmSetWindowAttribute(hwnd, 19, ref useDark, sizeof(int));
                }
            }
            catch { }
        }
    }

    sealed class ChildProcessJob : IDisposable
    {
        private IntPtr _handle;

        public ChildProcessJob()
        {
            _handle = NativeMethods.CreateJobObject(IntPtr.Zero, null);
            if (_handle == IntPtr.Zero) return;

            var info = new NativeMethods.JOBOBJECT_EXTENDED_LIMIT_INFORMATION();
            info.BasicLimitInformation.LimitFlags = NativeMethods.JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE;
            int length = Marshal.SizeOf(typeof(NativeMethods.JOBOBJECT_EXTENDED_LIMIT_INFORMATION));
            IntPtr ptr = Marshal.AllocHGlobal(length);
            try
            {
                Marshal.StructureToPtr(info, ptr, false);
                NativeMethods.SetInformationJobObject(_handle, NativeMethods.JobObjectExtendedLimitInformation, ptr, (uint)length);
            }
            finally
            {
                Marshal.FreeHGlobal(ptr);
            }
        }

        public bool Assign(Process process)
        {
            if (_handle == IntPtr.Zero || process == null || process.HasExited) return false;
            try { return NativeMethods.AssignProcessToJobObject(_handle, process.Handle); }
            catch { return false; }
        }

        public void Dispose()
        {
            if (_handle != IntPtr.Zero)
            {
                NativeMethods.CloseHandle(_handle);
                _handle = IntPtr.Zero;
            }
        }
    }

    sealed class AppPaths
    {
        public bool IsPackaged;
        public string BaseDir;
        public string NodeExe;
        public string ServerJs;
        public string WorkDir;
        public string JdkHome;
        public string WebViewUserDataDir;
        public string DbPath;
    }

    static class BackendHost
    {
        public static AppPaths ResolvePaths()
        {
            string baseDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);
            string pkgNode = Path.Combine(baseDir, "runtime", "node", "node.exe");
            string pkgServer = Path.Combine(baseDir, "app", "server", "index.js");

            if (File.Exists(pkgNode) && File.Exists(pkgServer))
            {
                string userData = Path.Combine(baseDir, "user-data");
                Directory.CreateDirectory(userData);
                return new AppPaths
                {
                    IsPackaged = true,
                    BaseDir = baseDir,
                    NodeExe = pkgNode,
                    ServerJs = pkgServer,
                    WorkDir = Path.Combine(baseDir, "app"),
                    JdkHome = Path.Combine(baseDir, "runtime", "jdk"),
                    WebViewUserDataDir = Path.Combine(userData, "webview2-cache"),
                    DbPath = Path.Combine(userData, "progress.sqlite"),
                };
            }

            string devServer = Path.Combine(baseDir, "server", "index.js");
            string nodeBin = File.Exists(@"C:\Program Files\nodejs\node.exe") ? @"C:\Program Files\nodejs\node.exe" : "node.exe";
            return new AppPaths
            {
                IsPackaged = false,
                BaseDir = baseDir,
                NodeExe = nodeBin,
                ServerJs = devServer,
                WorkDir = baseDir,
                JdkHome = "",
                WebViewUserDataDir = Path.Combine(baseDir, "data", "webview2-cache"),
                DbPath = "",
            };
        }

        public static HttpClient CreateLoopbackHttpClient(int timeoutMs)
        {
            // Never send 127.0.0.1 loopback requests through Clash/VPN/campus system proxies
            var handler = new HttpClientHandler { UseProxy = false };
            return new HttpClient(handler) { Timeout = TimeSpan.FromMilliseconds(timeoutMs) };
        }

        public static async Task<bool> CheckHealthAsync(string baseUrl, int timeoutMs = 600)
        {
            try
            {
                using (var client = CreateLoopbackHttpClient(timeoutMs))
                {
                    string body = await client.GetStringAsync(baseUrl.TrimEnd('/') + "/api/health");
                    return body.Contains("\"ok\":true") && body.Contains("JavaCombat");
                }
            }
            catch { return false; }
        }

        public static async Task<string> EnsureServerAsync(AppPaths paths, ChildProcessJob job, int requestedPort, string overrideDbPath, bool forceSpawn, Action<Process> onSpawned)
        {
            if (!forceSpawn)
            {
                string existingUrl = "http://127.0.0.1:" + requestedPort;
                if (await CheckHealthAsync(existingUrl, 450))
                    return existingUrl;
            }

            if (!File.Exists(paths.ServerJs))
                throw new FileNotFoundException("未找到后端入口文件：" + paths.ServerJs);

            string urlFile = Path.Combine(Path.GetTempPath(), "javacombat_url_" + Process.GetCurrentProcess().Id + "_" + Guid.NewGuid().ToString("N").Substring(0, 6) + ".txt");
            try { if (File.Exists(urlFile)) File.Delete(urlFile); } catch { }

            var psi = new ProcessStartInfo
            {
                FileName = paths.NodeExe,
                Arguments = "\"" + paths.ServerJs + "\"",
                WorkingDirectory = paths.WorkDir,
                UseShellExecute = false,
                CreateNoWindow = true,
                WindowStyle = ProcessWindowStyle.Hidden,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            };
            psi.EnvironmentVariables["HOST"] = "127.0.0.1";
            psi.EnvironmentVariables["PORT"] = requestedPort.ToString();
            psi.EnvironmentVariables["JAVACOMBAT_URL_FILE"] = urlFile;
            if (!string.IsNullOrEmpty(paths.JdkHome) && Directory.Exists(paths.JdkHome))
                psi.EnvironmentVariables["JAVACOMBAT_JDK_HOME"] = paths.JdkHome;
            string dbToUse = !string.IsNullOrEmpty(overrideDbPath) ? overrideDbPath : paths.DbPath;
            if (!string.IsNullOrEmpty(dbToUse))
                psi.EnvironmentVariables["JAVACOMBAT_DB_PATH"] = dbToUse;

            var stderrBuf = new StringBuilder();
            var proc = new Process { StartInfo = psi, EnableRaisingEvents = true };
            proc.OutputDataReceived += (s, e) => { };
            proc.ErrorDataReceived += (s, e) => { if (!string.IsNullOrEmpty(e.Data) && stderrBuf.Length < 2000) stderrBuf.AppendLine(e.Data); };
            proc.Start();
            proc.BeginOutputReadLine();
            proc.BeginErrorReadLine();
            if (job != null) job.Assign(proc);
            if (onSpawned != null) onSpawned(proc);

            var sw = Stopwatch.StartNew();
            string resolvedUrl = null;
            while (sw.ElapsedMilliseconds < 15000)
            {
                if (proc.HasExited)
                    throw new InvalidOperationException("内置服务启动后异常退出（code=" + proc.ExitCode + "）:\n" + stderrBuf.ToString());

                if (File.Exists(urlFile))
                {
                    try
                    {
                        string text = File.ReadAllText(urlFile, Encoding.UTF8).Trim();
                        if (text.StartsWith("http://"))
                        {
                            resolvedUrl = text;
                            break;
                        }
                    }
                    catch { }
                }
                await Task.Delay(120);
            }

            try { if (File.Exists(urlFile)) File.Delete(urlFile); } catch { }

            if (string.IsNullOrEmpty(resolvedUrl))
                throw new TimeoutException("内置服务启动超时（>15s）:\n" + stderrBuf.ToString());

            // Confirm health endpoint responds before navigating
            for (int i = 0; i < 15; i++)
            {
                if (await CheckHealthAsync(resolvedUrl, 600)) return resolvedUrl;
                await Task.Delay(100);
            }
            return resolvedUrl;
        }
    }

    sealed class StaticSplashCoverPanel : Panel
    {
        private readonly Image _bgImg;
        private Bitmap _scaledCache;
        public string StatusText { get; set; }
        public Color StatusColor { get; set; }
        public bool ShowErrorText { get; set; }

        public StaticSplashCoverPanel(AppPaths paths)
        {
            DoubleBuffered = true;
            ResizeRedraw = true;
            Dock = DockStyle.Fill;
            BackColor = Color.FromArgb(7, 8, 13);
            StatusText = "";
            StatusColor = Color.FromArgb(152, 152, 159);
            ShowErrorText = false;

            _bgImg = LoadSplashBitmap(paths);
        }

        private static Image LoadSplashBitmap(AppPaths paths)
        {
            string[] candidates = new[]
            {
                Path.Combine(paths.BaseDir, "app", "client", "dist", "splash-bg.jpg"),
                Path.Combine(paths.BaseDir, "client", "dist", "splash-bg.jpg"),
            };
            foreach (var c in candidates)
            {
                try
                {
                    if (!File.Exists(c)) continue;
                    byte[] bytes = File.ReadAllBytes(c);
                    using (var ms = new MemoryStream(bytes))
                    using (var tmp = Image.FromStream(ms))
                    {
                        return new Bitmap(tmp);
                    }
                }
                catch { }
            }
            return null;
        }

        protected override void OnResize(EventArgs eventargs)
        {
            base.OnResize(eventargs);
            InvalidateScaledCache();
        }

        private void InvalidateScaledCache()
        {
            if (_scaledCache != null)
            {
                _scaledCache.Dispose();
                _scaledCache = null;
            }
        }

        private void EnsureScaledCache(int w, int h)
        {
            if (_bgImg == null || w <= 0 || h <= 0) return;
            if (_scaledCache != null && _scaledCache.Width == w && _scaledCache.Height == h) return;
            InvalidateScaledCache();

            _scaledCache = new Bitmap(w, h);
            using (var g = Graphics.FromImage(_scaledCache))
            {
                g.Clear(BackColor);
                g.InterpolationMode = InterpolationMode.HighQualityBilinear;
                g.PixelOffsetMode = PixelOffsetMode.Half;

                // Match CSS object-fit: cover exactly for seamless WebView2 handoff
                float scale = Math.Max(w / (float)_bgImg.Width, h / (float)_bgImg.Height);
                float dw = _bgImg.Width * scale;
                float dh = _bgImg.Height * scale;
                float dx = (w - dw) / 2f;
                float dy = (h - dh) / 2f;
                g.DrawImage(_bgImg, new RectangleF(dx, dy, dw, dh));
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            int w = ClientSize.Width;
            int h = ClientSize.Height;
            var g = e.Graphics;

            if (_bgImg != null)
            {
                EnsureScaledCache(w, h);
                if (_scaledCache != null)
                {
                    g.DrawImageUnscaled(_scaledCache, 0, 0);
                }
            }
            else
            {
                g.Clear(BackColor);
            }

            if (ShowErrorText && !string.IsNullOrEmpty(StatusText))
            {
                using (var df = new Font("Microsoft YaHei UI", 10f, FontStyle.Regular))
                using (var db = new SolidBrush(StatusColor))
                using (var sf = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center })
                {
                    g.DrawString(StatusText, df, db, new RectangleF(24, h / 2f - 40f, w - 48, 80f), sf);
                }
            }
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                InvalidateScaledCache();
                try { if (_bgImg != null) _bgImg.Dispose(); } catch { }
            }
            base.Dispose(disposing);
        }
    }

    sealed class GameWindow : Form
    {
        public const string WindowTitle = "JavaCombat";
        private readonly AppPaths _paths;
        private readonly ChildProcessJob _job;
        private readonly bool _enableDevTools;
        private readonly StaticSplashCoverPanel _splashPanel;
        private WebView2 _webView;
        private Process _serverProc;
        private bool _isFullscreen;
        private FormBorderStyle _prevBorder = FormBorderStyle.Sizable;
        private FormWindowState _prevState = FormWindowState.Normal;
        private Rectangle _prevBounds;

        public GameWindow(AppPaths paths, ChildProcessJob job, bool enableDevTools)
        {
            _paths = paths;
            _job = job;
            _enableDevTools = enableDevTools;

            Text = WindowTitle;
            BackColor = Color.FromArgb(7, 8, 13);
            ForeColor = Color.FromArgb(245, 245, 247);
            StartPosition = FormStartPosition.CenterScreen;
            AutoScaleMode = AutoScaleMode.Dpi;
            KeyPreview = true;
            MinimumSize = new Size(860, 540);

            var wa = Screen.PrimaryScreen.WorkingArea;
            int w = Math.Min(1280, (int)(wa.Width * 0.9));
            int h = Math.Min(800, (int)(wa.Height * 0.9));
            Size = new Size(Math.Max(860, w), Math.Max(540, h));
            WindowState = FormWindowState.Maximized;

            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); }
            catch { }

            _splashPanel = new StaticSplashCoverPanel(_paths);
            Controls.Add(_splashPanel);

            HandleCreated += (s, e) => NativeMethods.EnableDarkTitlebar(Handle);
            Shown += OnWindowShown;
            FormClosing += OnWindowClosing;
        }

        private void ToggleFullscreen()
        {
            if (!_isFullscreen)
            {
                _prevBorder = FormBorderStyle;
                _prevState = WindowState;
                _prevBounds = Bounds;
                FormBorderStyle = FormBorderStyle.None;
                WindowState = FormWindowState.Maximized;
                _isFullscreen = true;
            }
            else
            {
                FormBorderStyle = _prevBorder;
                WindowState = _prevState;
                Bounds = _prevBounds;
                _isFullscreen = false;
            }
        }

        protected override bool ProcessCmdKey(ref Message msg, Keys keyData)
        {
            if (keyData == Keys.F11 || keyData == (Keys.Alt | Keys.Enter))
            {
                ToggleFullscreen();
                return true;
            }
            return base.ProcessCmdKey(ref msg, keyData);
        }

        private void SetSplashStatus(string text)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<string>(SetSplashStatus), text);
                return;
            }
            _splashPanel.StatusText = text;
            _splashPanel.Invalidate();
        }

        [MethodImpl(MethodImplOptions.NoInlining)]
        public static string TryGetWebView2Version()
        {
            try
            {
                string ver = CoreWebView2Environment.GetAvailableBrowserVersionString();
                return string.IsNullOrEmpty(ver) ? null : ver;
            }
            catch { return null; }
        }

        private void HideSplash()
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action(HideSplash));
                return;
            }
            if (!_splashPanel.Visible) return;
            _splashPanel.Visible = false;
            if (_webView != null) _webView.Focus();
        }

        private async void OnWindowShown(object sender, EventArgs e)
        {
            try
            {
                string url = await BackendHost.EnsureServerAsync(
                    _paths, _job, 3000, "", false, p => _serverProc = p);

                string wv2Ver = TryGetWebView2Version();
                if (string.IsNullOrEmpty(wv2Ver))
                {
                    LaunchFallbackAppMode(url);
                    return;
                }

                Directory.CreateDirectory(_paths.WebViewUserDataDir);
                var options = new CoreWebView2EnvironmentOptions("--proxy-bypass-list=127.0.0.1;localhost --autoplay-policy=no-user-gesture-required");
                var env = await CoreWebView2Environment.CreateAsync(null, _paths.WebViewUserDataDir, options);

                _webView = new WebView2
                {
                    Dock = DockStyle.Fill,
                    DefaultBackgroundColor = Color.FromArgb(7, 8, 13),
                };
                Controls.Add(_webView);
                _splashPanel.BringToFront();

                await _webView.EnsureCoreWebView2Async(env);
                var s = _webView.CoreWebView2.Settings;
                s.AreDefaultContextMenusEnabled = false;
                s.IsStatusBarEnabled = false;
                s.AreDevToolsEnabled = _enableDevTools;
                s.IsZoomControlEnabled = false;
                s.AreBrowserAcceleratorKeysEnabled = true;

                _webView.CoreWebView2.WebMessageReceived += (ws, args) =>
                {
                    try
                    {
                        if (args.TryGetWebMessageAsString() == "SPLASH_READY")
                            HideSplash();
                    }
                    catch { }
                };

                _webView.CoreWebView2.NewWindowRequested += (ws, args) =>
                {
                    args.Handled = true;
                    try
                    {
                        if (!string.IsNullOrEmpty(args.Uri) && args.Uri.StartsWith("http"))
                            Process.Start(new ProcessStartInfo(args.Uri) { UseShellExecute = true });
                    }
                    catch { }
                };

                _webView.NavigationCompleted += async (ws, args) =>
                {
                    // Fallback safety hide in case SPLASH_READY was skipped (e.g., reload)
                    await Task.Delay(1200);
                    HideSplash();
                };

                _webView.CoreWebView2.Navigate(url);
            }
            catch (Exception ex)
            {
                _splashPanel.ShowErrorText = true;
                _splashPanel.StatusColor = Color.FromArgb(255, 69, 58);
                _splashPanel.StatusText = "启动失败：" + ex.Message;
                _splashPanel.Invalidate();
                MessageBox.Show(this, "JavaCombat 启动失败：\r\n" + ex.Message, "启动错误", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
        }

        private void LaunchFallbackAppMode(string url)
        {
            Action openAppWindow = () =>
            {
                string edge = @"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe";
                string edge64 = @"C:\Program Files\Microsoft\Edge\Application\msedge.exe";
                string chrome = @"C:\Program Files\Google\Chrome\Application\chrome.exe";
                string browser = File.Exists(edge) ? edge : (File.Exists(edge64) ? edge64 : (File.Exists(chrome) ? chrome : null));

                if (browser != null)
                {
                    string appProfile = Path.Combine(_paths.WebViewUserDataDir, "browser-app-profile");
                    Directory.CreateDirectory(appProfile);
                    Process.Start(new ProcessStartInfo
                    {
                        FileName = browser,
                        Arguments = "--app=" + url + " --window-size=1360,840 --user-data-dir=\"" + appProfile + "\" --proxy-bypass-list=127.0.0.1;localhost --autoplay-policy=no-user-gesture-required",
                        UseShellExecute = true,
                    });
                }
                else
                {
                    Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
                }
            };

            openAppWindow();

            _splashPanel.ShowErrorText = true;
            _splashPanel.StatusColor = Color.FromArgb(48, 209, 88);
            _splashPanel.StatusText = "当前系统未安装 WebView2，已用无边框应用窗口启动！\r\n关闭本窗口即退出后台服务。";
            _splashPanel.Invalidate();

            var btnRow = new Panel { Dock = DockStyle.Bottom, Height = 58, BackColor = Color.FromArgb(30, 41, 59) };
            var reopenBtn = new Button
            {
                Text = "重新打开游戏窗口",
                Location = new Point(26, 12),
                Size = new Size(165, 34),
                FlatStyle = FlatStyle.Flat,
                BackColor = Color.FromArgb(245, 158, 11),
                ForeColor = Color.FromArgb(15, 23, 42),
                Font = new Font("Microsoft YaHei UI", 9f, FontStyle.Bold),
                Cursor = Cursors.Hand,
            };
            reopenBtn.FlatAppearance.BorderSize = 0;
            reopenBtn.Click += (s, e) => openAppWindow();

            var dlBtn = new Button
            {
                Text = "下载 WebView2 运行时（升级内嵌窗口）",
                Location = new Point(204, 12),
                Size = new Size(252, 34),
                FlatStyle = FlatStyle.Flat,
                BackColor = Color.FromArgb(51, 65, 85),
                ForeColor = Color.White,
                Font = new Font("Microsoft YaHei UI", 9f, FontStyle.Regular),
                Cursor = Cursors.Hand,
            };
            dlBtn.FlatAppearance.BorderColor = Color.FromArgb(100, 116, 139);
            dlBtn.Click += (s, e) =>
            {
                try { Process.Start(new ProcessStartInfo("https://go.microsoft.com/fwlink/p/?LinkId=2124703") { UseShellExecute = true }); }
                catch { }
            };

            btnRow.Controls.Add(reopenBtn);
            btnRow.Controls.Add(dlBtn);
            Controls.Add(btnRow);
            btnRow.BringToFront();

            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            MinimumSize = new Size(496, 260);
            ClientSize = new Size(482, 320);
            CenterToScreen();
        }

        private void OnWindowClosing(object sender, FormClosingEventArgs e)
        {
            try
            {
                if (_serverProc != null && !_serverProc.HasExited)
                    _serverProc.Kill();
            }
            catch { }
        }
    }

    static class Program
    {
        static int RunSmokeTest(int port)
        {
            string tmpDb = Path.Combine(Path.GetTempPath(), "javacombat_desktop_smoke_" + Guid.NewGuid().ToString("N").Substring(0, 8) + ".sqlite");
            Process childProc = null;
            try
            {
                string wv2Ver = "(not installed)";
                try { wv2Ver = CoreWebView2Environment.GetAvailableBrowserVersionString(); }
                catch { }
                Console.WriteLine("WEBVIEW2_VERSION: " + wv2Ver);

                var paths = BackendHost.ResolvePaths();
                using (var job = new ChildProcessJob())
                {
                    string url = BackendHost.EnsureServerAsync(paths, job, port, tmpDb, true, p => childProc = p).GetAwaiter().GetResult();
                    Console.WriteLine("SERVER_URL: " + url);
                    using (var client = BackendHost.CreateLoopbackHttpClient(5000))
                    {
                        string health = client.GetStringAsync(url + "/api/health").GetAwaiter().GetResult();
                        string boot = client.GetStringAsync(url + "/api/bootstrap").GetAwaiter().GetResult();
                        if (!health.Contains("\"ok\":true")) throw new Exception("Health check failed: " + health);
                        if (!boot.Contains("\"totalQuestions\":641")) throw new Exception("Bootstrap totalQuestions mismatch: " + boot.Substring(0, Math.Min(200, boot.Length)));
                        Console.WriteLine("HEALTH: " + health);
                        Console.WriteLine("BOOTSTRAP_TOTAL_641: OK");
                    }

                    // Test clean shutdown via Job Object close + kill
                    int pid = childProc != null ? childProc.Id : 0;
                    if (childProc != null && !childProc.HasExited)
                        childProc.Kill();
                    if (childProc != null)
                        childProc.WaitForExit(3000);
                    Console.WriteLine("CHILD_PID_CLEANED: " + pid + " exited=" + (childProc == null || childProc.HasExited));
                }

                Console.WriteLine("DESKTOP_SMOKE: PASS");
                return 0;
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("DESKTOP_SMOKE: FAIL " + ex.ToString());
                return 1;
            }
            finally
            {
                try { if (childProc != null && !childProc.HasExited) childProc.Kill(); } catch { }
                foreach (var ext in new[] { "", "-wal", "-shm" })
                {
                    try { if (File.Exists(tmpDb + ext)) File.Delete(tmpDb + ext); } catch { }
                }
            }
        }

        [STAThread]
        static int Main(string[] args)
        {
            bool smokeTest = false;
            bool enableDevTools = false;
            int port = 3099;

            foreach (var raw in args)
            {
                string a = (raw ?? "").Trim();
                if (a.Equals("--smoke-test", StringComparison.OrdinalIgnoreCase)) smokeTest = true;
                else if (a.Equals("--devtools", StringComparison.OrdinalIgnoreCase)) enableDevTools = true;
                else if (a.StartsWith("--port=", StringComparison.OrdinalIgnoreCase))
                {
                    int parsed;
                    if (int.TryParse(a.Substring(7), out parsed) && parsed > 0) port = parsed;
                }
            }

            if (smokeTest) return RunSmokeTest(port);

            NativeMethods.EnableHiDpi();

            bool createdNew;
            using (var mutex = new Mutex(true, @"Local\JavaCombatStudioDesktopApp", out createdNew))
            {
                if (!createdNew)
                {
                    IntPtr existing = NativeMethods.FindWindow(null, GameWindow.WindowTitle);
                    if (existing != IntPtr.Zero)
                    {
                        NativeMethods.ShowWindow(existing, NativeMethods.SW_RESTORE);
                        NativeMethods.SetForegroundWindow(existing);
                    }
                    return 0;
                }

                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);

                var paths = BackendHost.ResolvePaths();
                using (var job = new ChildProcessJob())
                using (var win = new GameWindow(paths, job, enableDevTools))
                {
                    Application.Run(win);
                }
            }
            return 0;
        }
    }
}
