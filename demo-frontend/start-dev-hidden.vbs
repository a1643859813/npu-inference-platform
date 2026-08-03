Set WshShell = CreateObject("WScript.Shell")
WshShell.CurrentDirectory = "D:\workspace\demo-frontend"
WshShell.Run "cmd.exe /c D:\node\node.exe D:\workspace\demo-frontend\node_modules\vite\bin\vite.js --host 127.0.0.1 > D:\workspace\demo-frontend\vite-dev.out.log 2> D:\workspace\demo-frontend\vite-dev.err.log", 0, False
