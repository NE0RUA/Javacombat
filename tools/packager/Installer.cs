using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Win32;

[assembly: AssemblyTitle("JavaCombat 安装")]
[assembly: AssemblyDescription("JavaCombat v1.2.1")]
[assembly: AssemblyCompany("JavaCombat Studio")]
[assembly: AssemblyProduct("JavaCombat")]
[assembly: AssemblyVersion("1.2.1.0")]
[assembly: AssemblyFileVersion("1.2.1.0")]

namespace JavaCombatInstaller
{
    static class PackageFooter
    {
        public static readonly byte[] Magic = Encoding.ASCII.GetBytes("JCPKG001");
        public const int FooterSize = 24; // 8-byte offset + 8-byte length + 8-byte magic

        public static bool TryRead(string exePath, out long offset, out long length)
        {
            offset = 0;
            length = 0;
            using (var fs = new FileStream(exePath, FileMode.Open, FileAccess.Read, FileShare.Read))
            {
                if (fs.Length < FooterSize) return false;
                fs.Seek(-FooterSize, SeekOrigin.End);
                using (var br = new BinaryReader(fs, Encoding.ASCII, true))
                {
                    offset = br.ReadInt64();
                    length = br.ReadInt64();
                    byte[] magic = br.ReadBytes(8);
                    for (int i = 0; i < 8; i++)
                    {
                        if (magic[i] != Magic[i]) return false;
                    }
                    if (offset < 0 || length <= 0 || offset + length + FooterSize > fs.Length)
                        return false;
                    return true;
                }
            }
        }
    }

    sealed class SubReadStream : Stream
    {
        private readonly Stream _baseStream;
        private readonly long _start;
        private readonly long _length;
        private long _pos;

        public SubReadStream(Stream baseStream, long start, long length)
        {
            _baseStream = baseStream;
            _start = start;
            _length = length;
            _pos = 0;
        }

        public override bool CanRead { get { return true; } }
        public override bool CanSeek { get { return true; } }
        public override bool CanWrite { get { return false; } }
        public override long Length { get { return _length; } }

        public override long Position
        {
            get { return _pos; }
            set
            {
                if (value < 0 || value > _length) throw new ArgumentOutOfRangeException("value");
                _pos = value;
            }
        }

        public override int Read(byte[] buffer, int offset, int count)
        {
            long remaining = _length - _pos;
            if (remaining <= 0) return 0;
            if (count > remaining) count = (int)remaining;
            _baseStream.Seek(_start + _pos, SeekOrigin.Begin);
            int read = _baseStream.Read(buffer, offset, count);
            _pos += read;
            return read;
        }

        public override long Seek(long offset, SeekOrigin origin)
        {
            long target;
            if (origin == SeekOrigin.Begin) target = offset;
            else if (origin == SeekOrigin.Current) target = _pos + offset;
            else target = _length + offset;
            if (target < 0 || target > _length) throw new IOException("Attempted to seek outside payload bounds.");
            _pos = target;
            return _pos;
        }

        public override void Flush() { }
        public override void SetLength(long value) { throw new NotSupportedException(); }
        public override void Write(byte[] buffer, int offset, int count) { throw new NotSupportedException(); }
    }

    static class InstallCore
    {
        public static string DefaultInstallDir()
        {
            return Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "JavaCombat");
        }

        public static void ExtractPayload(string exePath, string installDir, Action<int, string> onProgress)
        {
            long offset, length;
            if (!PackageFooter.TryRead(exePath, out offset, out length))
                throw new InvalidOperationException("安装包载荷校验失败（未找到有效的 JCPKG001 数据尾）。请确认安装包文件完整未损坏。");

            Directory.CreateDirectory(installDir);
            Directory.CreateDirectory(Path.Combine(installDir, "user-data"));

            string fullRoot = Path.GetFullPath(installDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
            string userDbPath = Path.GetFullPath(Path.Combine(installDir, "user-data", "progress.sqlite"));

            using (var fs = new FileStream(exePath, FileMode.Open, FileAccess.Read, FileShare.Read))
            using (var sub = new SubReadStream(fs, offset, length))
            using (var zip = new ZipArchive(sub, ZipArchiveMode.Read))
            {
                int total = Math.Max(1, zip.Entries.Count);
                int done = 0;

                foreach (var entry in zip.Entries)
                {
                    done++;
                    string rel = entry.FullName.Replace('/', Path.DirectorySeparatorChar).TrimStart(Path.DirectorySeparatorChar);
                    if (string.IsNullOrEmpty(rel)) continue;

                    string targetPath = Path.GetFullPath(Path.Combine(installDir, rel));
                    if (!targetPath.StartsWith(fullRoot, StringComparison.OrdinalIgnoreCase))
                        continue;

                    if (entry.FullName.EndsWith("/") || entry.FullName.EndsWith("\\"))
                    {
                        Directory.CreateDirectory(targetPath);
                    }
                    else
                    {
                        // Never overwrite existing user learning progress
                        if (string.Equals(targetPath, userDbPath, StringComparison.OrdinalIgnoreCase) && File.Exists(targetPath))
                        {
                            continue;
                        }
                        if (rel.StartsWith("user-data" + Path.DirectorySeparatorChar, StringComparison.OrdinalIgnoreCase) &&
                            rel.IndexOf(".sqlite", StringComparison.OrdinalIgnoreCase) >= 0 &&
                            File.Exists(targetPath))
                        {
                            continue;
                        }

                        string parent = Path.GetDirectoryName(targetPath);
                        if (!string.IsNullOrEmpty(parent))
                            Directory.CreateDirectory(parent);

                        entry.ExtractToFile(targetPath, true);
                    }

                    if (onProgress != null && (done == 1 || done == total || done % 15 == 0))
                    {
                        int pct = (int)Math.Round(done * 100.0 / total);
                        onProgress(Math.Min(99, Math.Max(1, pct)), string.Format("正在安装 {0}%", pct));
                    }
                }
            }
        }

        private static void CreateShortcut(string lnkPath, string targetPath, string workDir, string iconPath, string description)
        {
            string parent = Path.GetDirectoryName(lnkPath);
            if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);

            Type shellType = Type.GetTypeFromProgID("WScript.Shell");
            if (shellType == null) return;
            object shell = Activator.CreateInstance(shellType);
            object shortcut = shellType.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { lnkPath });
            Type scType = shortcut.GetType();
            scType.InvokeMember("TargetPath", BindingFlags.SetProperty, null, shortcut, new object[] { targetPath });
            scType.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, shortcut, new object[] { workDir });
            scType.InvokeMember("Description", BindingFlags.SetProperty, null, shortcut, new object[] { description });
            if (!string.IsNullOrEmpty(iconPath) && File.Exists(iconPath))
            {
                scType.InvokeMember("IconLocation", BindingFlags.SetProperty, null, shortcut, new object[] { iconPath + ",0" });
            }
            scType.InvokeMember("Save", BindingFlags.InvokeMethod, null, shortcut, null);
        }

        public static void RegisterShortcutsAndUninstall(string installDir, bool desktopShortcut, bool startMenuShortcut)
        {
            string appExe = Path.Combine(installDir, "JavaCombat.exe");
            string uninstaller = Path.Combine(installDir, "卸载JavaCombat.bat");
            string iconPath = File.Exists(appExe) ? appExe : Path.Combine(installDir, "javacombat.ico");

            if (desktopShortcut)
            {
                string desktop = Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
                CreateShortcut(
                    Path.Combine(desktop, "JavaCombat.lnk"),
                    appExe,
                    installDir,
                    iconPath,
                    "JavaCombat");
            }

            if (startMenuShortcut)
            {
                string programs = Environment.GetFolderPath(Environment.SpecialFolder.Programs);
                string groupDir = Path.Combine(programs, "JavaCombat");
                CreateShortcut(
                    Path.Combine(groupDir, "JavaCombat.lnk"),
                    appExe,
                    installDir,
                    iconPath,
                    "JavaCombat");
                CreateShortcut(
                    Path.Combine(groupDir, "卸载 JavaCombat.lnk"),
                    uninstaller,
                    installDir,
                    Path.Combine(installDir, "javacombat.ico"),
                    "卸载 JavaCombat");
            }

            try
            {
                using (var key = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\JavaCombat"))
                {
                    if (key != null)
                    {
                        key.SetValue("DisplayName", "JavaCombat v1.2.1");
                        key.SetValue("DisplayVersion", "1.2.1");
                        key.SetValue("Publisher", "JavaCombat Studio");
                        key.SetValue("InstallLocation", installDir);
                        key.SetValue("DisplayIcon", iconPath);
                        key.SetValue("UninstallString", "\"" + uninstaller + "\"");
                        key.SetValue("NoModify", 1, RegistryValueKind.DWord);
                        key.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                    }
                }
            }
            catch { /* non-fatal */ }
        }

        public static void LaunchApp(string installDir)
        {
            string appExe = Path.Combine(installDir, "JavaCombat.exe");
            if (File.Exists(appExe))
            {
                Process.Start(new ProcessStartInfo
                {
                    FileName = appExe,
                    WorkingDirectory = installDir,
                    UseShellExecute = true,
                });
                return;
            }
            string launcher = Path.Combine(installDir, "启动JavaCombat_调试模式.bat");
            if (!File.Exists(launcher)) return;
            Process.Start(new ProcessStartInfo
            {
                FileName = "cmd.exe",
                Arguments = "/c \"" + launcher + "\"",
                WorkingDirectory = installDir,
                UseShellExecute = true,
            });
        }
    }

    sealed class ThemePalette
    {
        public bool IsDark;
        public Color WindowBg;
        public Color HeaderBg;
        public Color TextPrimary;
        public Color TextSecondary;
        public Color InputBg;
        public Color InputText;
        public Color SecBtnBg;
        public Color SecBtnText;
        public Color SecBtnBorder;
        public Color PriBtnBg;
        public Color PriBtnText;
        public Color Accent;
        public Color TitleColor;
        public Color LaunchColor;

        public static bool IsSystemLightTheme()
        {
            try
            {
                using (var key = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize"))
                {
                    if (key != null)
                    {
                        object val = key.GetValue("AppsUseLightTheme");
                        if (val != null)
                            return Convert.ToInt32(val) != 0;
                    }
                }
            }
            catch { }
            return true;
        }

        public static ThemePalette FromSystem()
        {
            bool light = IsSystemLightTheme();
            if (light)
            {
                return new ThemePalette
                {
                    IsDark = false,
                    WindowBg = Color.FromArgb(245, 245, 247),
                    HeaderBg = Color.FromArgb(255, 255, 255),
                    TextPrimary = Color.FromArgb(28, 28, 30),
                    TextSecondary = Color.FromArgb(82, 82, 91),
                    InputBg = Color.FromArgb(255, 255, 255),
                    InputText = Color.FromArgb(24, 24, 27),
                    SecBtnBg = Color.FromArgb(255, 255, 255),
                    SecBtnText = Color.FromArgb(24, 24, 27),
                    SecBtnBorder = Color.FromArgb(203, 213, 225),
                    PriBtnBg = Color.FromArgb(245, 158, 11),
                    PriBtnText = Color.FromArgb(17, 24, 39),
                    Accent = Color.FromArgb(245, 158, 11),
                    TitleColor = Color.FromArgb(180, 83, 9),
                    LaunchColor = Color.FromArgb(180, 83, 9),
                };
            }
            return new ThemePalette
            {
                IsDark = true,
                WindowBg = Color.FromArgb(17, 19, 26),
                HeaderBg = Color.FromArgb(26, 29, 39),
                TextPrimary = Color.FromArgb(245, 245, 247),
                TextSecondary = Color.FromArgb(156, 163, 175),
                InputBg = Color.FromArgb(34, 38, 52),
                InputText = Color.FromArgb(248, 250, 252),
                SecBtnBg = Color.FromArgb(39, 44, 60),
                SecBtnText = Color.FromArgb(241, 245, 249),
                SecBtnBorder = Color.FromArgb(62, 70, 92),
                PriBtnBg = Color.FromArgb(245, 158, 11),
                PriBtnText = Color.FromArgb(11, 13, 20),
                Accent = Color.FromArgb(245, 158, 11),
                TitleColor = Color.FromArgb(251, 191, 36),
                LaunchColor = Color.FromArgb(251, 191, 36),
            };
        }
    }

    sealed class InstallerForm : Form
    {
        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int attrValue, int attrSize);

        [DllImport("user32.dll")]
        private static extern bool SetProcessDpiAwarenessContext(IntPtr value);

        [DllImport("shcore.dll")]
        private static extern int SetProcessDpiAwareness(int value);

        [DllImport("user32.dll")]
        private static extern bool SetProcessDPIAware();

        public static void EnableHiDpi()
        {
            try { if (SetProcessDpiAwarenessContext((IntPtr)(-4))) return; }
            catch { }
            try { if (SetProcessDpiAwareness(2) == 0) return; }
            catch { }
            try { SetProcessDPIAware(); }
            catch { }
        }

        private readonly TableLayoutPanel _root;
        private readonly TableLayoutPanel _headerPanel;
        private readonly Panel _accentBar;
        private readonly Label _titleLabel;
        private readonly PictureBox _iconBox;
        private readonly Label _pathLabel;
        private readonly TextBox _pathBox;
        private readonly Button _browseBtn;
        private readonly CheckBox _chkDesktop;
        private readonly CheckBox _chkStartMenu;
        private readonly CheckBox _chkLaunch;
        private readonly ProgressBar _progress;
        private readonly Label _statusLabel;
        private readonly Button _installBtn;
        private readonly Button _cancelBtn;
        private readonly Bitmap _iconBmp;
        private bool _installing;
        private float _dpiScale = 1f;

        private int S(int px)
        {
            return Math.Max(1, (int)Math.Round(px * _dpiScale));
        }

        public InstallerForm()
        {
            using (var g = CreateGraphics())
            {
                _dpiScale = Math.Max(1f, g.DpiX / 96f);
            }

            Text = "JavaCombat 安装";
            FormBorderStyle = FormBorderStyle.FixedDialog;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            AutoScaleMode = AutoScaleMode.None;
            Font = new Font("Microsoft YaHei UI", 9.5f, FontStyle.Regular);
            DoubleBuffered = true;

            try
            {
                Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
                if (Icon != null) _iconBmp = Icon.ToBitmap();
            }
            catch { }

            _root = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                ColumnCount = 1,
                RowCount = 3,
                Margin = Padding.Empty,
                Padding = Padding.Empty,
            };
            _root.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f));
            _root.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // header
            _root.RowStyles.Add(new RowStyle(SizeType.Absolute, S(3))); // accent bar
            _root.RowStyles.Add(new RowStyle(SizeType.Percent, 100f)); // body

            // Header with icon + stacked title/subtitle
            _headerPanel = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                ColumnCount = 2,
                RowCount = 1,
                Margin = Padding.Empty,
                Padding = new Padding(S(24), S(18), S(24), S(16)),
            };
            _headerPanel.ColumnStyles.Add(new ColumnStyle(SizeType.AutoSize));
            _headerPanel.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f));
            _headerPanel.RowStyles.Add(new RowStyle(SizeType.AutoSize));

            _iconBox = new PictureBox
            {
                Size = new Size(S(38), S(38)),
                SizeMode = PictureBoxSizeMode.Zoom,
                Margin = new Padding(0, 0, S(12), 0),
                Anchor = AnchorStyles.Left,
                Image = _iconBmp,
                BackColor = Color.Transparent,
            };

            _titleLabel = new Label
            {
                Text = "JavaCombat v1.2.1",
                Font = new Font("Microsoft YaHei UI", 14f, FontStyle.Bold),
                AutoSize = true,
                Anchor = AnchorStyles.Left,
                Margin = Padding.Empty,
                UseCompatibleTextRendering = false,
            };

            _headerPanel.Controls.Add(_iconBox, 0, 0);
            _headerPanel.Controls.Add(_titleLabel, 1, 0);

            _accentBar = new Panel
            {
                Dock = DockStyle.Fill,
                Margin = Padding.Empty,
            };

            // Minimal body: path selector + 3 options + Next/Cancel buttons
            var body = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                ColumnCount = 1,
                RowCount = 7,
                Margin = Padding.Empty,
                Padding = new Padding(S(24), S(18), S(24), S(18)),
                BackColor = Color.Transparent,
            };
            body.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f));
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 0 pathLabel
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 1 pathRow
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 2 checksRow
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 3 launch check
            body.RowStyles.Add(new RowStyle(SizeType.Percent, 100f)); // 4 flexible spacer
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 5 status + progress
            body.RowStyles.Add(new RowStyle(SizeType.AutoSize)); // 6 buttons

            _pathLabel = new Label
            {
                Text = "安装目录",
                AutoSize = true,
                Dock = DockStyle.Fill,
                Margin = new Padding(0, 0, 0, S(6)),
                UseCompatibleTextRendering = false,
            };

            var pathRow = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                ColumnCount = 2,
                RowCount = 1,
                Margin = new Padding(0, 0, 0, S(14)),
                Padding = Padding.Empty,
                BackColor = Color.Transparent,
            };
            pathRow.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f));
            pathRow.ColumnStyles.Add(new ColumnStyle(SizeType.AutoSize));
            pathRow.RowStyles.Add(new RowStyle(SizeType.AutoSize));

            _pathBox = new TextBox
            {
                Text = InstallCore.DefaultInstallDir(),
                Dock = DockStyle.Fill,
                Anchor = AnchorStyles.Left | AnchorStyles.Right,
                BorderStyle = BorderStyle.FixedSingle,
                Margin = new Padding(0, S(2), S(10), S(2)),
            };
            _browseBtn = new Button
            {
                Text = "浏览...",
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                MinimumSize = new Size(S(88), S(30)),
                Padding = new Padding(S(12), S(3), S(12), S(3)),
                FlatStyle = FlatStyle.Flat,
                Cursor = Cursors.Hand,
                Margin = Padding.Empty,
                Anchor = AnchorStyles.Right,
                UseCompatibleTextRendering = false,
            };
            _browseBtn.Click += OnBrowse;
            pathRow.Controls.Add(_pathBox, 0, 0);
            pathRow.Controls.Add(_browseBtn, 1, 0);

            var checksRow = new FlowLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                FlowDirection = FlowDirection.LeftToRight,
                WrapContents = true,
                Margin = new Padding(0, 0, 0, S(6)),
                Padding = Padding.Empty,
                BackColor = Color.Transparent,
            };
            _chkDesktop = new CheckBox
            {
                Text = "创建桌面快捷方式",
                Checked = true,
                AutoSize = true,
                Margin = new Padding(0, 0, S(22), S(4)),
                UseCompatibleTextRendering = false,
            };
            _chkStartMenu = new CheckBox
            {
                Text = "创建开始菜单快捷方式",
                Checked = true,
                AutoSize = true,
                Margin = new Padding(0, 0, 0, S(4)),
                UseCompatibleTextRendering = false,
            };
            checksRow.Controls.Add(_chkDesktop);
            checksRow.Controls.Add(_chkStartMenu);

            _chkLaunch = new CheckBox
            {
                Text = "安装完成后立即启动 JavaCombat",
                Checked = true,
                AutoSize = true,
                Margin = new Padding(0, 0, 0, S(12)),
                UseCompatibleTextRendering = false,
            };

            var progStack = new TableLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                ColumnCount = 1,
                RowCount = 2,
                Margin = new Padding(0, 0, 0, S(16)),
                Padding = Padding.Empty,
                BackColor = Color.Transparent,
            };
            progStack.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f));
            progStack.RowStyles.Add(new RowStyle(SizeType.AutoSize));
            progStack.RowStyles.Add(new RowStyle(SizeType.AutoSize));

            _statusLabel = new Label
            {
                Text = "",
                AutoSize = true,
                Dock = DockStyle.Fill,
                AutoEllipsis = true,
                Margin = new Padding(0, 0, 0, S(4)),
                UseCompatibleTextRendering = false,
                Visible = false,
            };
            _progress = new ProgressBar
            {
                Dock = DockStyle.Fill,
                Height = S(10),
                Minimum = 0,
                Maximum = 100,
                Value = 0,
                Margin = Padding.Empty,
                Visible = false,
            };
            progStack.Controls.Add(_statusLabel, 0, 0);
            progStack.Controls.Add(_progress, 0, 1);

            var btnRow = new FlowLayoutPanel
            {
                Dock = DockStyle.Fill,
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                FlowDirection = FlowDirection.RightToLeft,
                WrapContents = false,
                Margin = Padding.Empty,
                Padding = Padding.Empty,
                BackColor = Color.Transparent,
            };
            _cancelBtn = new Button
            {
                Text = "取消",
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                MinimumSize = new Size(S(88), S(34)),
                Padding = new Padding(S(14), S(4), S(14), S(4)),
                FlatStyle = FlatStyle.Flat,
                Cursor = Cursors.Hand,
                Margin = new Padding(S(10), 0, 0, 0),
                UseCompatibleTextRendering = false,
            };
            _cancelBtn.Click += (s, e) => Close();

            _installBtn = new Button
            {
                Text = "下一步",
                AutoSize = true,
                AutoSizeMode = AutoSizeMode.GrowAndShrink,
                MinimumSize = new Size(S(104), S(34)),
                Padding = new Padding(S(18), S(4), S(18), S(4)),
                FlatStyle = FlatStyle.Flat,
                Font = new Font("Microsoft YaHei UI", 9.5f, FontStyle.Bold),
                Cursor = Cursors.Hand,
                Margin = Padding.Empty,
                UseCompatibleTextRendering = false,
            };
            _installBtn.FlatAppearance.BorderSize = 0;
            _installBtn.Click += OnInstallClick;

            btnRow.Controls.Add(_cancelBtn);
            btnRow.Controls.Add(_installBtn);

            body.Controls.Add(_pathLabel, 0, 0);
            body.Controls.Add(pathRow, 0, 1);
            body.Controls.Add(checksRow, 0, 2);
            body.Controls.Add(_chkLaunch, 0, 3);
            body.Controls.Add(new Panel { Height = S(6), Margin = Padding.Empty, BackColor = Color.Transparent }, 0, 4);
            body.Controls.Add(progStack, 0, 5);
            body.Controls.Add(btnRow, 0, 6);

            _root.Controls.Add(_headerPanel, 0, 0);
            _root.Controls.Add(_accentBar, 0, 1);
            _root.Controls.Add(body, 0, 2);
            Controls.Add(_root);

            ApplySystemTheme();
            RecalculateWindowSize();

            HandleCreated += (s, e) => ApplyTitlebarTheme(ThemePalette.FromSystem().IsDark);
            SystemEvents.UserPreferenceChanged += OnUserPreferenceChanged;
            FormClosed += (s, e) =>
            {
                SystemEvents.UserPreferenceChanged -= OnUserPreferenceChanged;
                if (_iconBmp != null) _iconBmp.Dispose();
            };
            FormClosing += (s, e) =>
            {
                if (_installing) e.Cancel = true;
            };
        }

        private void RecalculateWindowSize()
        {
            int targetW = S(520);
            _pathLabel.MaximumSize = new Size(targetW - S(48), 0);
            _statusLabel.MaximumSize = new Size(targetW - S(48), 0);
            Size pref = _root.GetPreferredSize(new Size(targetW, 0));
            int targetH = Math.Max(S(286), pref.Height + S(12));
            ClientSize = new Size(targetW, targetH);
        }

        private void ApplyTitlebarTheme(bool isDark)
        {
            try
            {
                int useDark = isDark ? 1 : 0;
                if (DwmSetWindowAttribute(Handle, 20, ref useDark, sizeof(int)) != 0)
                    DwmSetWindowAttribute(Handle, 19, ref useDark, sizeof(int));
            }
            catch { }
        }

        private void ApplySystemTheme()
        {
            var p = ThemePalette.FromSystem();
            BackColor = p.WindowBg;
            ForeColor = p.TextPrimary;
            _headerPanel.BackColor = p.HeaderBg;
            _accentBar.BackColor = p.Accent;
            _titleLabel.ForeColor = p.TitleColor;
            _pathLabel.ForeColor = p.TextSecondary;
            _pathBox.BackColor = p.InputBg;
            _pathBox.ForeColor = p.InputText;
            _browseBtn.BackColor = p.SecBtnBg;
            _browseBtn.ForeColor = p.SecBtnText;
            _browseBtn.FlatAppearance.BorderColor = p.SecBtnBorder;
            _chkDesktop.ForeColor = p.TextPrimary;
            _chkStartMenu.ForeColor = p.TextPrimary;
            _chkLaunch.ForeColor = p.LaunchColor;
            _statusLabel.ForeColor = p.TextSecondary;
            _installBtn.BackColor = p.PriBtnBg;
            _installBtn.ForeColor = p.PriBtnText;
            _cancelBtn.BackColor = p.SecBtnBg;
            _cancelBtn.ForeColor = p.SecBtnText;
            _cancelBtn.FlatAppearance.BorderColor = p.SecBtnBorder;
            if (IsHandleCreated) ApplyTitlebarTheme(p.IsDark);
        }

        private void OnUserPreferenceChanged(object sender, UserPreferenceChangedEventArgs e)
        {
            if (e.Category == UserPreferenceCategory.General || e.Category == UserPreferenceCategory.Color)
            {
                if (InvokeRequired) BeginInvoke(new Action(ApplySystemTheme));
                else ApplySystemTheme();
            }
        }

        private void OnBrowse(object sender, EventArgs e)
        {
            using (var dlg = new FolderBrowserDialog())
            {
                dlg.Description = "选择安装目录";
                dlg.SelectedPath = _pathBox.Text;
                if (dlg.ShowDialog(this) == DialogResult.OK)
                {
                    string selected = dlg.SelectedPath.Trim();
                    if (!selected.EndsWith("JavaCombat", StringComparison.OrdinalIgnoreCase))
                        selected = Path.Combine(selected, "JavaCombat");
                    _pathBox.Text = selected;
                }
            }
        }

        private void UpdateUi(int pct, string text)
        {
            if (InvokeRequired)
            {
                BeginInvoke(new Action<int, string>(UpdateUi), pct, text);
                return;
            }
            _progress.Value = Math.Min(100, Math.Max(0, pct));
            _statusLabel.Text = text;
            _statusLabel.Visible = !string.IsNullOrEmpty(text);
            _progress.Visible = true;
        }

        private async void OnInstallClick(object sender, EventArgs e)
        {
            string targetDir = _pathBox.Text.Trim();
            if (string.IsNullOrEmpty(targetDir))
            {
                MessageBox.Show(this, "请选择安装目录。", "提示", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return;
            }

            bool makeDesktop = _chkDesktop.Checked;
            bool makeStart = _chkStartMenu.Checked;
            bool launch = _chkLaunch.Checked;
            string exePath = Application.ExecutablePath;

            _installing = true;
            _statusLabel.Visible = true;
            _progress.Visible = true;
            _statusLabel.Text = "正在安装 0%";
            _installBtn.Enabled = false;
            _cancelBtn.Enabled = false;
            _browseBtn.Enabled = false;
            _pathBox.Enabled = false;
            _chkDesktop.Enabled = false;
            _chkStartMenu.Enabled = false;
            _chkLaunch.Enabled = false;

            try
            {
                await Task.Run(() =>
                {
                    InstallCore.ExtractPayload(exePath, targetDir, (pct, msg) => UpdateUi(pct, msg));
                    UpdateUi(99, "正在安装 99%");
                    InstallCore.RegisterShortcutsAndUninstall(targetDir, makeDesktop, makeStart);
                });

                UpdateUi(100, "安装完成");
                _installing = false;

                if (launch)
                {
                    InstallCore.LaunchApp(targetDir);
                    Close();
                }
                else
                {
                    MessageBox.Show(
                        this,
                        "JavaCombat 安装完成。\r\n" + targetDir,
                        "安装完成",
                        MessageBoxButtons.OK,
                        MessageBoxIcon.Information);
                    Close();
                }
            }
            catch (Exception ex)
            {
                _installing = false;
                _installBtn.Enabled = true;
                _cancelBtn.Enabled = true;
                _browseBtn.Enabled = true;
                _pathBox.Enabled = true;
                _chkDesktop.Enabled = true;
                _chkStartMenu.Enabled = true;
                _chkLaunch.Enabled = true;
                UpdateUi(0, "安装失败：" + ex.Message);
                MessageBox.Show(this, "安装过程中出错：\r\n" + ex.Message, "安装失败", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
        }
    }

    static class Program
    {
        [STAThread]
        static int Main(string[] args)
        {
            bool silent = false;
            bool noShortcuts = false;
            bool noLaunch = false;
            string dir = InstallCore.DefaultInstallDir();

            foreach (var raw in args)
            {
                string a = (raw ?? "").Trim();
                if (a.Equals("--silent", StringComparison.OrdinalIgnoreCase) || a.Equals("/S", StringComparison.OrdinalIgnoreCase))
                    silent = true;
                else if (a.Equals("--no-shortcuts", StringComparison.OrdinalIgnoreCase))
                    noShortcuts = true;
                else if (a.Equals("--no-launch", StringComparison.OrdinalIgnoreCase))
                    noLaunch = true;
                else if (a.StartsWith("--dir=", StringComparison.OrdinalIgnoreCase))
                    dir = a.Substring(6).Trim().Trim('"');
            }

            if (silent)
            {
                try
                {
                    string exePath = Application.ExecutablePath;
                    InstallCore.ExtractPayload(exePath, dir, null);
                    if (!noShortcuts)
                        InstallCore.RegisterShortcutsAndUninstall(dir, true, true);
                    if (!noLaunch)
                        InstallCore.LaunchApp(dir);
                    return 0;
                }
                catch (Exception ex)
                {
                    Console.Error.WriteLine(ex.ToString());
                    return 1;
                }
            }

            InstallerForm.EnableHiDpi();
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new InstallerForm());
            return 0;
        }
    }
}
