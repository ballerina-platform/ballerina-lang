// Copyright (c) 2026 WSO2 LLC. (http://www.wso2.com).
//
// WSO2 LLC. licenses this file to you under the Apache License,
// Version 2.0 (the "License"); you may not use this file except
// in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied.  See the License for the
// specific language governing permissions and limitations
// under the License.

const int STRAND_COUNT = 8;
const int PUSH_COUNT = 100000;

type Line record {|
    string id;
    int qty;
|};

isolated function pushExplicit(int[] target, int count) {
    foreach int i in 0 ..< count {
        target.push(i);
    }
}

function pushInferred(int[] target, int count) {
    foreach int i in 0 ..< count {
        target.push(i);
    }
}

public function pushPublic(int[] target, int count) {
    foreach int i in 0 ..< count {
        target.push(i);
    }
}

isolated function pushToAll(int count, int[]... targets) {
    foreach int[] target in targets {
        foreach int i in 0 ..< count {
            target.push(i);
        }
    }
}

function stageLines(Line[] target, int count) {
    foreach int i in 0 ..< count {
        target.push({id: i.toString(), qty: 1});
    }
}

isolated function sumOf(int[] & readonly values, int extra) returns int {
    int total = extra;
    foreach int value in values {
        total += value;
    }
    return total;
}

isolated function answer() returns int {
    return 42;
}

class Box {
    int[] items = [];

    isolated function push(int count) {
        foreach int i in 0 ..< count {
            self.items.push(i);
        }
    }
}

isolated class IsolatedCounter {
    private int count = 0;

    isolated function increment() {
        lock {
            self.count += 1;
        }
    }
}

function testStartIsolatedFunctionWithSharedArg() {
    int[] shared = [];
    future<()>[] futures = [];
    foreach int _ in 0 ..< STRAND_COUNT {
        future<()> f = start pushExplicit(shared, PUSH_COUNT);
        futures.push(f);
    }
    waitAll(futures);
    assertEquality(STRAND_COUNT * PUSH_COUNT, shared.length());
}

function testStartInferredIsolatedFunctionWithSharedArg() {
    int[] shared = [];
    future<()>[] futures = [];
    foreach int _ in 0 ..< STRAND_COUNT {
        future<()> f = start pushInferred(shared, PUSH_COUNT);
        futures.push(f);
    }
    waitAll(futures);
    assertEquality(STRAND_COUNT * PUSH_COUNT, shared.length());
}

function testStartIsolatedMethodWithNonIsolatedReceiver() {
    Box box = new;
    future<()>[] futures = [];
    foreach int _ in 0 ..< STRAND_COUNT {
        future<()> f = start box.push(PUSH_COUNT);
        futures.push(f);
    }
    waitAll(futures);
    assertEquality(STRAND_COUNT * PUSH_COUNT, box.items.length());
}

function testStartIsolatedFunctionWithSharedRestArg() {
    int[] shared = [];
    future<()>[] futures = [];
    foreach int _ in 0 ..< STRAND_COUNT {
        future<()> f = start pushToAll(PUSH_COUNT, shared);
        futures.push(f);
    }
    waitAll(futures);
    assertEquality(STRAND_COUNT * PUSH_COUNT, shared.length());
}

function testStartInferredIsolatedFunctionWithSharedRecordList() {
    Line[] staged = [];
    future<()>[] futures = [];
    foreach int _ in 0 ..< STRAND_COUNT {
        future<()> f = start stageLines(staged, PUSH_COUNT);
        futures.push(f);
    }
    waitAll(futures);
    int total = 0;
    foreach Line line in staged {
        total += line.qty;
    }
    assertEquality(STRAND_COUNT * PUSH_COUNT, total);
}

function startIsolatedFunctionWithIsolatedArgs() {
    int[] & readonly values = [1, 2, 3];
    future<int> _ = start sumOf(values, 10);
}

function startIsolatedFunctionWithNoArgs() {
    future<int> _ = start answer();
}

function startIsolatedMethodWithIsolatedReceiver() {
    IsolatedCounter counter = new;
    future<()> _ = start counter.increment();
}

function startIsolatedFunctionWithSharedArgAndStrandAnnotation() {
    int[] shared = [];
    future<()> _ = @strand {thread: "any"} start pushExplicit(shared, 10);
}

function startNonIsolatedFunctionWithSharedArg() {
    int[] shared = [];
    future<()> _ = start pushPublic(shared, 10);
}

function waitAll(future<()>[] futures) {
    foreach future<()> f in futures {
        checkpanic wait f;
    }
}

const ASSERTION_ERROR_REASON = "AssertionError";

function assertEquality(anydata expected, anydata actual) {
    if expected == actual {
        return;
    }

    panic error(ASSERTION_ERROR_REASON,
                message = "expected '" + expected.toString() + "', found '" + actual.toString() + "'");
}
