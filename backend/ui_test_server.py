"""Deterministic host for QuizReaderTest when instrumentation argument quizBridge=true."""
from http.server import ThreadingHTTPServer
from unittest.mock import patch

import quiz_server

if __name__ == "__main__":
    question = "Which letter came second?"
    evidence = {"paragraph": 2, "quote": "b b b"}
    selected = {"question": question, "answer_span": "b", "evidence": evidence}
    quiz = {"question": question, "options": ["a", "b", "c", "d"], "correct_index": 1,
            "explanation": "It was b.", "evidence": evidence}

    def model_reply(prompt, key, options):
        from json import dumps
        return dumps(quiz if "SELECTED FOCUS" in prompt else selected), "fixture"

    quiz_server.Handler.fosta_key = "fixture"
    with patch.object(quiz_server, "complete", model_reply), ThreadingHTTPServer(
        ("127.0.0.1", 18081), quiz_server.Handler
    ) as server:
        server.serve_forever()
