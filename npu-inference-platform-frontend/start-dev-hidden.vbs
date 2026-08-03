Set WshShell = CreateObject("WScript.Shell")
WshShell.CurrentDirectory = "D:\workspace\npu-inference-platform-frontend"
WshShell.Run "cmd.exe /c D:\node\node.exe D:\workspace\npu-inference-platform-frontend\node_modules\vite\bin\vite.js --host 127.0.0.1 > D:\workspace\npu-inference-platform-frontend\vite-dev.out.log 2> D:\workspace\npu-inference-platform-frontend\vite-dev.err.log", 0, False
