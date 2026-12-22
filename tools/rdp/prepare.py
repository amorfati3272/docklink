"""Apply once, only to the temporary pinned upstream checkout."""
from pathlib import Path
import sys

source = Path(sys.argv[1]) / 'android_freerdp.c'
text = source.read_text()
old = 'if (inst)\n\t\tfreerdp_client_context_free(inst->context);'
new = """if (inst && inst->context)
	{
		/* DockLink frees from a separate executor after the terminal callback. */
		androidContext* ctx = (androidContext*)inst->context;
		if (ctx->thread)
		{
			if (WaitForSingleObject(ctx->thread, INFINITE) != WAIT_OBJECT_0)
				return;
			CloseHandle(ctx->thread);
			ctx->thread = nullptr;
		}
		freerdp_client_context_free(inst->context);
	}"""
if text.count(old) != 1:
    raise SystemExit("Unexpected upstream context teardown")
source.write_text(text.replace(old, new).replace(
    'if (!argv)\n\t\treturn JNI_TRUE;', 'if (!argv)\n\t\treturn JNI_FALSE;'))

# Avoid an unbounded number of compiler processes on constrained runners.
ssl = source.parents[5] / 'cmake' / 'ExternalOpenSSL.cmake'
ssl.write_text(ssl.read_text().replace("make -j SHLIB_EXT", "make -j2 SHLIB_EXT"))
